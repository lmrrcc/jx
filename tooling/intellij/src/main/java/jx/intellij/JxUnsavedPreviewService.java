package jx.intellij;

import com.intellij.codeInsight.daemon.DaemonCodeAnalyzer;
import com.intellij.ide.impl.TrustedProjects;
import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.openapi.wm.WindowManager;
import com.intellij.util.concurrency.AppExecutorUtil;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import jx.development.PreviewGateway;
import jx.development.PreviewProtocol;
import static jx.development.PreviewProtocol.Action.*;
import org.jetbrains.annotations.NotNull;

/** Explicit unsaved preview. All document access happens on the EDT; transport
 * uses the shared bounded worker. Neither this service nor its client saves files. */
@Service(Service.Level.PROJECT)
public final class JxUnsavedPreviewService implements Disposable {
    private record Submitted(Document document, long version) {}
    private final Project project;
    private final PreviewGateway gateway = new PreviewGateway();
    private final ScheduledFuture<?> timer;
    private volatile Path module;
    private boolean busy, starting;
    private volatile boolean dirty, disposed;
    private long epoch, revision, nextStatus;
    private Map<String, Submitted> submitted = Map.of();
    private volatile Map<Document, List<PreviewProtocol.Problem>> diagnostics = Map.of();
    private volatile Map<Document, Long> versions = Map.of();
    private PreviewGateway.Result lastResult;

    public JxUnsavedPreviewService(Project project) {
        this.project = project;
        EditorFactory.getInstance().getEventMulticaster().addDocumentListener(new DocumentListener() {
            @Override public void documentChanged(@NotNull DocumentEvent event) {
                if (module != null) { dirty = true; clear(); }
            }
        }, this);
        var connection = project.getMessageBus().connect(this);
        connection.subscribe(com.intellij.openapi.fileEditor.FileEditorManagerListener.FILE_EDITOR_MANAGER,
                new com.intellij.openapi.fileEditor.FileEditorManagerListener() {
                    @Override public void fileClosed(@NotNull FileEditorManager manager, @NotNull com.intellij.openapi.vfs.VirtualFile file) {
                        if (module != null) { dirty = true; clear(); }
                    }
                });
        ApplicationManager.getApplication().getMessageBus().connect(this).subscribe(
                com.intellij.AppTopics.FILE_DOCUMENT_SYNC, new com.intellij.openapi.fileEditor.FileDocumentManagerListener() {
                    @Override public void beforeDocumentSaving(@NotNull Document document) { ui(() -> { if (module != null) { dirty = true; clear(); } }); }
                    @Override public void fileContentReloaded(@NotNull com.intellij.openapi.vfs.VirtualFile file, @NotNull Document document) {
                        if (module != null) { dirty = true; clear(); }
                    }
                });
        timer = AppExecutorUtil.getAppScheduledExecutorService().scheduleWithFixedDelay(
                () -> ui(this::tick), 100, 100, TimeUnit.MILLISECONDS);
    }
    static JxUnsavedPreviewService getInstance(Project project) { return project.getService(JxUnsavedPreviewService.class); }
    public void start(Path source) {
        ApplicationManager.getApplication().assertIsDispatchThread();
        if (disposed || module != null || starting) return;
        if (!TrustedProjects.isTrusted(project)) { error("Trust this project before previewing application code."); return; }
        var roots = Arrays.stream(com.intellij.openapi.roots.ProjectRootManager.getInstance(project).getContentRoots())
                .filter(file -> file.isInLocalFileSystem()).map(file -> Path.of(file.getPath())).toList();
        starting = true; long requested = ++epoch;
        CompletableFuture.supplyAsync(() -> {
            try {
                Path selected = jx.development.DevelopmentProject.discover(source).module();
                boolean contained = false;
                for (Path root : roots) {
                    // Imported projects may retain missing content roots. They
                    // confer no trust and must not hide an existing valid root.
                    if (!Files.isDirectory(root)) continue;
                    if (selected.startsWith(root.toRealPath())) { contained = true; break; }
                }
                if (!contained) throw new java.io.IOException("The preview module must belong to this trusted project's content roots.");
                return selected;
            } catch (java.io.IOException failure) { throw new CompletionException(failure); }
        }, AppExecutorUtil.getAppExecutorService()).thenCompose(path ->
                request(path, CLAIM, List.of()).thenApply(ignored -> path)).whenComplete((path, failure) -> ui(() -> {
            starting = false;
            if (disposed || epoch != requested) {
                if (path != null) request(path, RELEASE, List.of());
                return;
            }
            if (failure != null) { error(message(failure)); return; }
            module = path; dirty = true; revision = 0;
            status("starting"); tick();
        }));
    }
    public boolean isActive() { return module != null || starting; }
    public void stop() {
        ApplicationManager.getApplication().assertIsDispatchThread();
        epoch++; starting = false;
        Path previous = module; module = null; clear(); submitted = Map.of(); lastResult = null;
        status("stopped");
        if (previous != null) request(previous, RELEASE, List.of()).whenComplete((ignored, failure) -> {
            if (failure != null) ui(() -> error(message(failure)));
        });
    }
    private CompletableFuture<PreviewGateway.Result> request(Path path, PreviewProtocol.Action action, List<PreviewProtocol.Buffer> buffers) {
        return gateway.request(new PreviewGateway.Request(path.toUri().toString(), action, buffers));
    }
    private void tick() {
        if (disposed || module == null || busy || !dirty && System.nanoTime() < nextStatus) return;
        if (!TrustedProjects.isTrusted(project)) { stop(); return; }
        Path selected = module; long requested = epoch; busy = true;
        CompletableFuture<PreviewGateway.Result> operation;
        boolean replacing = dirty;
        try {
            if (replacing) {
                dirty = false; clear();
                var documents = new LinkedHashSet<Document>();
                var manager = FileDocumentManager.getInstance();
                for (var file : FileEditorManager.getInstance(project).getOpenFiles()) {
                    Document document = manager.getCachedDocument(file); if (document != null) documents.add(document);
                }
                documents.addAll(Arrays.asList(manager.getUnsavedDocuments()));
                var buffers = new ArrayList<PreviewProtocol.Buffer>();
                var captured = new LinkedHashMap<String, Submitted>();
                for (Document document : documents) {
                    var file = manager.getFile(document);
                    if (file == null || !file.isInLocalFileSystem() || !ProjectFileIndex.getInstance(project).isInContent(file)) continue;
                    Path path = Path.of(file.getPath()).toAbsolutePath().normalize();
                    if (!path.startsWith(selected)) continue;
                    String relative = selected.relativize(path).toString().replace('\\', '/');
                    if (!PreviewProtocol.sourcePath(relative)) continue;
                    captured.put(relative, new Submitted(document, document.getModificationStamp()));
                    if (manager.isDocumentUnsaved(document))
                        buffers.add(new PreviewProtocol.Buffer(relative, document.getModificationStamp(), document.getText()));
                }
                submitted = Map.copyOf(captured);
                operation = request(selected, REPLACE, buffers);
            } else operation = request(selected, STATUS, List.of());
        } catch (RuntimeException failure) { busy = false; stop(); error(message(failure)); return; }
        operation.whenComplete((result, failure) -> ui(() -> {
            busy = false;
            if (disposed || requested != epoch || !selected.equals(module)) return;
            if (failure != null) { stop(); error(message(failure)); return; }
            if (replacing) revision = result.acceptedRevision();
            nextStatus = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(400);
            if (dirty) return;
            status(result.phase().name().toLowerCase(Locale.ROOT));
            if (result.completedRevision() != revision || result.acceptedRevision() != revision || result.equals(lastResult)) return;
            for (Submitted value : submitted.values()) if (value.document().getModificationStamp() != value.version()) return;
            lastResult = result;
            var grouped = new LinkedHashMap<Document, List<PreviewProtocol.Problem>>();
            var stamps = new LinkedHashMap<Document, Long>();
            for (var problem : result.problems()) {
                Submitted value = submitted.get(problem.path());
                if (value == null || problem.end() > value.document().getTextLength()) continue;
                grouped.computeIfAbsent(value.document(), ignored -> new ArrayList<>()).add(problem);
                stamps.put(value.document(), value.version());
            }
            grouped.replaceAll((document, problems) -> List.copyOf(problems));
            versions = Map.copyOf(stamps); diagnostics = Map.copyOf(grouped);
            DaemonCodeAnalyzer.getInstance(project).restart();
        }));
    }
    /** Called by daemon annotators; stamps reject any result superseded by typing. */
    List<PreviewProtocol.Problem> problems(Document document) {
        Long stamp = versions.get(document);
        return stamp != null && document.getModificationStamp() == stamp ? diagnostics.getOrDefault(document, List.of()) : List.of();
    }
    private void clear() { diagnostics = Map.of(); versions = Map.of(); lastResult = null; }
    private void status(String text) {
        var bar = WindowManager.getInstance().getStatusBar(project);
        if (bar != null) bar.setInfo("JX unsaved preview: " + text);
    }
    private void error(String text) {
        if (!project.isDisposed() && !disposed) NotificationGroupManager.getInstance().getNotificationGroup("JX Development")
                .createNotification("JX unsaved preview", text, NotificationType.ERROR).notify(project);
    }
    private void ui(Runnable action) {
        ApplicationManager.getApplication().invokeLater(() -> { if (!project.isDisposed()) action.run(); }, ModalityState.nonModal());
    }
    private static String message(Throwable failure) {
        while (failure instanceof CompletionException && failure.getCause() != null) failure = failure.getCause();
        return failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage();
    }
    @Override public void dispose() {
        disposed = true; epoch++; timer.cancel(false); gateway.close(); clear(); submitted = Map.of();
    }
}
