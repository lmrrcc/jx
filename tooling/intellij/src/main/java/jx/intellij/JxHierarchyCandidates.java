package jx.intellij;

import com.intellij.openapi.components.Service;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ProjectRootModificationTracker;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.psi.JavaRecursiveElementWalkingVisitor;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiManager;
import com.intellij.psi.PsiTypeParameter;
import com.intellij.psi.util.CachedValue;
import com.intellij.psi.util.CachedValueProvider;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.psi.util.PsiModificationTracker;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/** Project-owned, read-action-only lexical summaries; native Java resolves every query.
 * No retained PSI, subscriptions, application-global cache or build work. */
@Service(Service.Level.PROJECT)
public final class JxHierarchyCandidates {
    private static final Logger LOG = Logger.getInstance(JxHierarchyCandidates.class);
    private static final int MAX_CLASSES = 100_000;
    private static final Key<CachedValue<Map<String, List<VirtualFile>>>> CANDIDATES = Key.create("jx.java.hierarchy.files");
    private final Project project;
    // Source strings come from the bounded projection (10000 files / 64Mi chars).
    // Each successful rebuild replaces this map and removes deleted/out-of-root files.
    // Compute outside the lock; concurrent read actions may scan twice, never publish
    // an unfinished summary or retain symbols from an old Java injection.
    private Map<VirtualFile, Summary> summaries = Map.of();
    private record Summary(String source, Set<String> superNames, int declarations) {}

    public JxHierarchyCandidates(Project project) { this.project = project; }

    Map<String, List<VirtualFile>> candidates() {
        return CachedValuesManager.getManager(project).getCachedValue(project, CANDIDATES,
                () -> CachedValueProvider.Result.create(readCandidates(),
                        PsiModificationTracker.getInstance(project).forLanguage(JxLanguage.INSTANCE),
                        VirtualFileManager.getInstance(), ProjectRootModificationTracker.getInstance(project),
                        DumbService.getInstance(project).getModificationTracker()), false);
    }

    private Map<String, List<VirtualFile>> readCandidates() {
        Map<VirtualFile, Summary> previous;
        synchronized (this) { previous = summaries; }
        var current = new LinkedHashMap<VirtualFile, Summary>();
        var byName = new LinkedHashMap<String, List<VirtualFile>>();
        int count = 0;
        var snapshot = JxJavaProjection.getInstance(project).snapshot();
        for (var entry : snapshot.files().entrySet()) {
            ProgressManager.checkCanceled();
            var generated = snapshot.generated().get(entry.getKey());
            if (generated == null) continue;
            var virtual = entry.getValue();
            String content = generated.source().content();
            Summary summary = previous.get(virtual);
            if (summary == null || !summary.source().equals(content)) summary = scan(virtual, content);
            if (summary == null) continue;
            if (count + summary.declarations() > MAX_CLASSES) {
                LOG.warn("JX native hierarchy analysis exceeds its 100000-class budget; remaining files are not indexed");
                break;
            }
            count += summary.declarations();
            current.put(virtual, summary);
            for (String name : summary.superNames()) byName.computeIfAbsent(name, ignored -> new ArrayList<>()).add(virtual);
        }
        byName.replaceAll((name, files) -> List.copyOf(files));
        var result = Map.copyOf(byName);
        synchronized (this) { summaries = Map.copyOf(current); }
        return result;
    }

    private Summary scan(VirtualFile virtual, String content) {
        JxDirectInheritorsSearch.scanned(project, virtual);
        var file = PsiManager.getInstance(project).findFile(virtual);
        var view = JxSourceNavigation.view(file);
        if (view.isEmpty()) return null;
        var source = view.orElseThrow();
        var names = new LinkedHashSet<String>();
        int[] count = {0};
        source.javaFile().accept(new JavaRecursiveElementWalkingVisitor() {
            @Override public void visitClass(@NotNull PsiClass candidate) {
                ProgressManager.checkCanceled();
                if (!(candidate instanceof PsiTypeParameter) && source.copied(JxDirectInheritorsSearch.anchor(candidate)).isPresent()) {
                    count[0]++;
                    if (count[0] > MAX_CLASSES) { stopWalking(); return; }
                    names.addAll(JxDirectInheritorsSearch.declaredSupers(candidate));
                }
                super.visitClass(candidate);
            }
        });
        return new Summary(content, Set.copyOf(names), count[0]);
    }
}
