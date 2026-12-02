package jx.intellij;

import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.module.JavaModuleType;
import com.intellij.openapi.module.ModuleManager;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VfsUtil;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.PsiManager;
import com.intellij.testFramework.PsiTestUtil;
import com.intellij.testFramework.fixtures.JavaCodeInsightFixtureTestCase;
import java.nio.file.Files;

/** A heavy project fixture is required: light fixtures prohibit additional modules. */
public final class JxJavaGutterModuleTest extends JavaCodeInsightFixtureTestCase {
    public void testJxUnrelatedModuleCannotSupplyAnOverridingMethod() throws Exception { unrelated(true, false); }
    public void testNativeJavaUnrelatedModuleCannotSupplyAnOverridingMethod() throws Exception { unrelated(false, false); }
    public void testJxChildUnrelatedModuleCannotSupplyAnOverridingMethod() throws Exception { unrelated(true, true); }
    public void testJxChildOfJavaUnrelatedModuleCannotSupplyAnOverridingMethod() throws Exception { unrelated(false, true); }
    private void unrelated(boolean jx, boolean childJx) throws Exception {
        myFixture.setCaresAboutInjection(false);
        com.intellij.ide.impl.TrustedProjects.setTrusted(getProject(), false);
        var path = Files.createTempDirectory("jx-gutter-module-");
        var directory = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path);
        assertNotNull(directory);
        var module = PsiTestUtil.addModule(getProject(), JavaModuleType.getModuleType(), "unrelated", directory);
        try {
            PsiTestUtil.addSourceRoot(module, directory);
            var source = myFixture.addFileToProject("gutters/Screen." + (jx ? "jx" : "java"), """
                    package gutters;
                    public class Screen {
                        Object view() { return %s; }
                        public String label() { return "source"; }
                    }
                    """.formatted(jx ? "<span>stable</span>" : "null"));
            var child = WriteCommandAction.writeCommandAction(getProject()).compute(() -> {
                var other = directory.createChildDirectory(this, "other");
                var file = other.createChildData(this, "Child." + (childJx ? "jx" : "java"));
                VfsUtil.saveText(file, """
                        package other;
                        public class Child extends gutters.Screen { public String label() { return "unrelated"; } }
                        """);
                return PsiManager.getInstance(getProject()).findFile(file);
            });
            assertSame(module, ProjectFileIndex.getInstance(getProject()).getModuleForFile(child.getVirtualFile()));
            assertNotSame("No project-wide declaration leakage", (jx ? JxJavaProjection.javaFile(source) : (PsiJavaFile) source).getClasses()[0],
                    (childJx ? JxJavaProjection.javaFile(child) : (PsiJavaFile) child).getClasses()[0].getSuperClass());
            myFixture.configureFromExistingVirtualFile(source.getVirtualFile());
            myFixture.getEditor().getCaretModel().moveToOffset(source.getText().indexOf("label()"));
            var markers = myFixture.findGuttersAtCaret();
            assertTrue("An unrelated module cannot contribute a target: "
                    + markers.stream().map(item -> item.getTooltipText()).toList(), markers.isEmpty());
            // The same physical child becomes a real override only after adding the
            // module dependency. Prove both discovery and native click navigation.
            com.intellij.openapi.roots.ModuleRootModificationUtil.addDependency(module, getModule());
            assertSame((jx ? JxJavaProjection.javaFile(source) : (PsiJavaFile) source).getClasses()[0],
                    (childJx ? JxJavaProjection.javaFile(child) : (PsiJavaFile) child).getClasses()[0].getSuperClass());
            markers = myFixture.findGuttersAtCaret();
            assertEquals(1, markers.size());
            assertTrue(markers.getFirst().getTooltipText().contains("Child"));
            var renderer = (com.intellij.openapi.editor.markup.GutterIconRenderer) markers.getFirst();
            var action = renderer.getClickAction();
            assertNotNull(action);
            var click = new java.awt.event.MouseEvent(myFixture.getEditor().getContentComponent(),
                    java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, 1, false);
            action.actionPerformed(com.intellij.openapi.actionSystem.AnActionEvent.createFromAnAction(action, click,
                    "test", com.intellij.openapi.actionSystem.DataContext.EMPTY_CONTEXT));
            com.intellij.testFramework.PlatformTestUtil.waitWithEventsDispatching("Native target must open", () -> {
                var selected = com.intellij.openapi.fileEditor.FileEditorManager.getInstance(getProject()).getSelectedTextEditor();
                return selected != null && child.getText().equals(selected.getDocument().getText());
            }, 10);
            var selected = com.intellij.openapi.fileEditor.FileEditorManager.getInstance(getProject()).getSelectedTextEditor();
            assertEquals(child.getText().indexOf("label()"), selected.getCaretModel().getOffset());
        } finally {
            WriteAction.run(() -> ModuleManager.getInstance(getProject()).disposeModule(module));
            FileUtil.delete(path.toFile());
        }
    }
}
