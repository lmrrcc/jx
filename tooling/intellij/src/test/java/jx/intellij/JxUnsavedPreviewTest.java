package jx.intellij;

import com.intellij.ide.impl.TrustedProjects;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import java.nio.file.*;
import java.util.List;
import jx.development.*;

public final class JxUnsavedPreviewTest extends BasePlatformTestCase {
    @Override protected com.intellij.testFramework.fixtures.TempDirTestFixture createTempDirTestFixture() {
        return new com.intellij.testFramework.fixtures.impl.TempDirTestFixtureImpl();
    }
    public void testExplicitPreviewUsesNativeUnsavedDocumentsAndRejectsOldDiagnostics() throws Exception {
        TrustedProjects.setTrusted(getProject(), true);
        myFixture.addFileToProject("pom.xml", "<project/>");
        String saved = "class App { String value = \"saved\"; }";
        var psi = myFixture.addFileToProject("src/main/jx/App.jx", saved);
        myFixture.openFileInEditor(psi.getVirtualFile());
        var document = FileDocumentManager.getInstance().getDocument(psi.getVirtualFile());
        assertNotNull(document);
        FileDocumentManager.getInstance().saveDocument(document);
        Path source = Path.of(psi.getVirtualFile().getPath());
        Path module = source.getParent().getParent().getParent().getParent().toRealPath();
        var contentRoot = psi.getVirtualFile().getParent().getParent().getParent().getParent();
        com.intellij.testFramework.PsiTestUtil.addContentRoot(getModule(), contentRoot);
        assertTrue(com.intellij.openapi.roots.ProjectFileIndex.getInstance(getProject()).isInContent(psi.getVirtualFile()));
        var service = JxUnsavedPreviewService.getInstance(getProject());
        try (var backend = new PreviewSession(module)) {
            backend.phase(PreviewProtocol.Phase.READY);
            assertFalse(service.isActive());
            assertTrue(backend.snapshot().owner().isEmpty());
            service.start(source);
            PlatformTestUtil.waitWithEventsDispatching("Preview did not attach", () -> !backend.snapshot().owner().isEmpty(), 10);
            WriteCommandAction.runWriteCommandAction(getProject(), () -> document.setText("class App { String value = 123; }"));
            PlatformTestUtil.waitWithEventsDispatching("Unsaved document did not reach development service",
                    () -> backend.snapshot().buffers().stream().anyMatch(buffer -> buffer.text().contains("123")), 10);
            var broken = backend.snapshot();
            int at = document.getText().indexOf("123");
            backend.completed(broken, "a".repeat(64), false,
                    List.of(new PreviewProtocol.Problem("src/main/jx/App.jx", at, at + 3, "ERROR", "test.type", "wrong type")), "failed");
            PlatformTestUtil.waitWithEventsDispatching("Preview diagnostic did not return to native document",
                    () -> !service.problems(document).isEmpty(), 10);
            assertEquals(at, service.problems(document).getFirst().start());
            WriteCommandAction.runWriteCommandAction(getProject(), () -> document.setText(saved.replace("saved", "unsaved")));
            assertTrue("Typing must clear prior revision diagnostics immediately", service.problems(document).isEmpty());
            PlatformTestUtil.waitWithEventsDispatching("Corrected buffer did not replace old revision",
                    () -> backend.snapshot().revision() > broken.revision(), 10);
            backend.completed(broken, "b".repeat(64), false,
                    List.of(new PreviewProtocol.Problem("src/main/jx/App.jx", 0, 1, "ERROR", "test.stale", "stale")), "stale");
            backend.completed(backend.snapshot(), "c".repeat(64), true, List.of(), "");
            assertTrue(service.problems(document).isEmpty());
            assertEquals("Preview cannot save authored sources", saved, Files.readString(source));
            service.stop();
            PlatformTestUtil.waitWithEventsDispatching("Stop did not release unsaved sources", () -> backend.snapshot().owner().isEmpty(), 10);
            assertEquals(saved, Files.readString(source));
            assertTrue(FileDocumentManager.getInstance().isDocumentUnsaved(document));
        } finally {
            service.stop();
            com.intellij.testFramework.PsiTestUtil.removeContentEntry(getModule(), contentRoot);
        }
    }
}
