package jx.intellij;

import com.intellij.codeInsight.daemon.GutterMark;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.editor.markup.GutterIconRenderer;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.PsiTestUtil;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import java.nio.file.Path;

/** Real daemon gutters and their native navigation, including declarations after expanded markup. */
public final class JxJavaGutterTest extends LightJavaCodeInsightFixtureTestCase {
    private boolean trusted;
    @Override protected LightProjectDescriptor getProjectDescriptor() { return JAVA_25; }
    @Override protected void setUp() throws Exception {
        super.setUp(); myFixture.setCaresAboutInjection(false);
        trusted = com.intellij.ide.impl.TrustedProjects.isTrusted(getProject());
        com.intellij.ide.impl.TrustedProjects.setTrusted(getProject(), false);
        var servers = com.intellij.platform.lsp.api.LspServerManager.getInstance(getProject());
        servers.stopServers(JxLspSupportProvider.class);
        PlatformTestUtil.waitWithEventsDispatching("Stop unrelated LSP daemon restarts",
                () -> servers.getServersForProvider(JxLspSupportProvider.class).stream().noneMatch(server ->
                        server.getState() == com.intellij.platform.lsp.api.LspServerState.Initializing
                                || server.getState() == com.intellij.platform.lsp.api.LspServerState.Running), 10);
        Path core = Path.of(System.getProperty("jx.repositoryRoot")).resolve("jx-core/target/classes");
        PsiTestUtil.addLibrary(getTestRootDisposable(), getModule(), "jx-core", core.getParent().toString(), core.getFileName().toString());
    }
    @Override protected void tearDown() throws Exception {
        try { com.intellij.ide.impl.TrustedProjects.setTrusted(getProject(), trusted); }
        finally { super.tearDown(); }
    }

    public void testNativeJavaImplementationGutterNavigates() { implementation(false); }
    public void testJxImplementationGutterAfterMarkupNavigates() { implementation(true); }

    public void testJxOverrideGutterAfterMarkupNavigates() {
        var target = myFixture.addFileToProject("gutters/Parent.java",
                "package gutters; public class Parent { public String label() { return \"parent\"; } }");
        var source = myFixture.addFileToProject("gutters/Screen.jx", """
                package gutters;
                public class Screen extends Parent {
                    Object view() { return <section><span>one</span><span>two</span><span>three</span></section>; }
                    @Override public String label() { return "child"; }
                }
                """);
        navigate(source, target, "Overrid", "Parent");
    }

    public void testJxOverriddenMethodNavigatesToIndexedJavaChild() { inherited(false, true); }
    public void testJxImplementedAbstractMethodNavigatesToIndexedJavaChild() { inherited(true, true); }
    public void testNativeJavaImplementedAbstractMethodNavigatesToChild() { inherited(true, false); }

    private void inherited(boolean abstractMethod, boolean jx) {
        var target = myFixture.addFileToProject("gutters/Child.java", """
                package gutters;
                public class Child extends Screen {
                    @Override public String label() { return "child"; }
                }
                """);
        var source = myFixture.addFileToProject("gutters/Screen." + (jx ? "jx" : "java"), """
                package gutters;
                public %s class Screen {
                    Object view() { return %s; }
                    public %s
                }
                """.formatted(abstractMethod ? "abstract" : "",
                        jx ? "<section><span>one</span><span>two</span><span>three</span></section>" : "null", abstractMethod
                        ? "abstract String label();" : "String label() { return \"parent\"; }"));
        navigate(source, target, abstractMethod ? "Implement" : "Overrid", "Child");
    }

    public void testNativeJavaOptionHidesOnlyItsMappedMethodMarker() {
        var provider = com.intellij.codeInsight.daemon.LineMarkerProviders.getInstance()
                .allForLanguage(com.intellij.lang.java.JavaLanguage.INSTANCE).stream()
                .filter(com.intellij.codeInsight.daemon.impl.JavaLineMarkerProvider.class::isInstance)
                .map(com.intellij.codeInsight.daemon.impl.JavaLineMarkerProvider.class::cast).findFirst().orElseThrow();
        var option = java.util.Arrays.stream(provider.getOptions()).filter(item -> item.getId().equals("java.implementing"))
                .findFirst().orElseThrow();
        boolean enabled = option.isEnabled();
        try {
            com.intellij.codeInsight.daemon.LineMarkerSettings.getSettings().setEnabled(option, false);
            myFixture.addFileToProject("gutters/Contract.java", "package gutters; public interface Contract { String label(); }");
            var source = myFixture.addFileToProject("gutters/Screen.jx", """
                    package gutters;
                    public class Screen implements Contract {
                        @Override public String label() { return "child"; }
                    }
                    """);
            myFixture.configureFromExistingVirtualFile(source.getVirtualFile());
            myFixture.getEditor().getCaretModel().moveToOffset(source.getText().indexOf("label()"));
            assertTrue(myFixture.findGuttersAtCaret().isEmpty());
            assertTrue("Host Run action remains available", myFixture.findAllGutters().stream()
                    .anyMatch(mark -> JxRunLineMarkerProvider.TOOLTIP.equals(mark.getTooltipText())));
        } finally {
            com.intellij.codeInsight.daemon.LineMarkerSettings.getSettings().setEnabled(option, enabled);
        }
    }

    public void testUnsavedSuperclassChangeRecomputesNativeTarget() {
        var parent = myFixture.addFileToProject("gutters/Parent.java",
                "package gutters; public class Parent { public String label() { return \"parent\"; } }");
        var replacement = myFixture.addFileToProject("gutters/Replacement.java",
                "package gutters; public class Replacement { public String label() { return \"replacement\"; } }");
        var source = myFixture.addFileToProject("gutters/Screen.jx", """
                package gutters;
                public class Screen extends Parent {
                    Object view() { return <section><span>stable markup</span></section>; }
                    @Override public String label() { return "child"; }
                }
                """);
        navigate(source, parent, "Overrid", "Parent");
        var document = com.intellij.psi.PsiDocumentManager.getInstance(getProject()).getDocument(source);
        String changed = source.getText().replace("extends Parent", "extends Replacement");
        com.intellij.openapi.command.WriteCommandAction.runWriteCommandAction(getProject(), () -> document.setText(changed));
        com.intellij.psi.PsiDocumentManager.getInstance(getProject()).commitAllDocuments();
        navigate(source, replacement, "Overrid", "Replacement");
        assertEquals(changed, source.getText());
    }

    public void testNativeClassRenderMarkerExcludesGeneratedDescriptors() throws Exception {
        var text = java.nio.file.Files.readString(Path.of(System.getProperty("jx.repositoryRoot"))
                .resolve("tooling/test-fixtures/classes/EditorClass.jx"));
        var source = myFixture.addFileToProject("editor/classes/EditorClass.jx", text);
        myFixture.configureFromExistingVirtualFile(source.getVirtualFile());
        myFixture.doHighlighting();
        var markers = com.intellij.codeInsight.daemon.impl.DaemonCodeAnalyzerImpl.getLineMarkers(
                myFixture.getEditor().getDocument(), getProject());
        var inheritance = markers.stream().filter(marker -> marker.getIcon() == com.intellij.icons.AllIcons.Gutter.OverridingMethod
                || marker.getIcon() == com.intellij.icons.AllIcons.Gutter.ImplementingMethod).toList();
        assertFalse("Authored class lifecycle must expose native inheritance markers", inheritance.isEmpty());
        assertTrue(inheritance.stream().anyMatch(marker -> marker.getElement() != null && marker.getElement().getText().equals("render")));
        for (var marker : inheritance) {
            assertNotNull(marker.getElement());
            assertSame("Only host source leaves own the display anchor", source, marker.getElement().getContainingFile());
            assertEquals(marker.getElement().getTextRange().getStartOffset(), marker.startOffset);
            assertEquals(marker.getElement().getTextRange().getEndOffset(), marker.endOffset);
            assertTrue(source.getTextRange().containsRange(marker.startOffset, marker.endOffset));
            assertFalse(marker.getElement().getText().startsWith("__Jx"));
        }
    }

    public void testPackagePrivateMethodIsNotOverriddenAcrossPackages() {
        myFixture.addFileToProject("other/Child.java", """
                package other;
                public class Child extends gutters.Screen { public String label() { return "unrelated"; } }
                """);
        var source = myFixture.addFileToProject("gutters/Screen.jx", """
                package gutters;
                public class Screen {
                    Object view() { return <span>stable</span>; }
                    String label() { return "package"; }
                }
                """);
        noInheritanceMarker(source);
    }

    public void testAbstractRedeclarationOfConcreteMethodMatchesNativeJavaIcon() {
        myFixture.addFileToProject("gutters/Parent.java",
                "package gutters; public class Parent { public String label() { return \"parent\"; } }");
        var java = myFixture.addFileToProject("gutters/JavaScreen.java", """
                package gutters;
                public abstract class JavaScreen extends Parent { @Override public abstract String label(); }
                """);
        var jx = myFixture.addFileToProject("gutters/JxScreen.jx", """
                package gutters;
                public abstract class JxScreen extends Parent {
                    Object view() { return <span>stable</span>; }
                    @Override public abstract String label();
                }
                """);
        myFixture.configureFromExistingVirtualFile(java.getVirtualFile());
        myFixture.getEditor().getCaretModel().moveToOffset(java.getText().indexOf("label()"));
        var nativeMarks = myFixture.findGuttersAtCaret();
        assertEquals(1, nativeMarks.size());
        myFixture.configureFromExistingVirtualFile(jx.getVirtualFile());
        myFixture.getEditor().getCaretModel().moveToOffset(jx.getText().indexOf("label()"));
        var jxMarks = myFixture.findGuttersAtCaret();
        assertEquals(1, jxMarks.size());
        assertEquals(nativeMarks.getFirst().getIcon(), jxMarks.getFirst().getIcon());
    }

    private void noInheritanceMarker(PsiFile source) {
        myFixture.configureFromExistingVirtualFile(source.getVirtualFile());
        myFixture.getEditor().getCaretModel().moveToOffset(source.getText().indexOf("label()"));
        assertTrue("An unrelated method must not become an implementation target", myFixture.findGuttersAtCaret().isEmpty());
    }

    private void implementation(boolean jx) {
        var target = myFixture.addFileToProject("gutters/Contract.java",
                "package gutters; public interface Contract { String label(); }");
        String body = jx ? "<section><span>one</span><span>two</span><span>three</span></section>" : "null";
        var source = myFixture.addFileToProject("gutters/Screen." + (jx ? "jx" : "java"), """
                package gutters;
                public class Screen implements Contract {
                    Object view() { return %s; }
                    @Override public String label() { return "child"; }
                }
                """.formatted(body));
        navigate(source, target, "Implement", "Contract");
    }

    private void navigate(PsiFile source, PsiFile target, String verb, String owner) {
        myFixture.configureFromExistingVirtualFile(source.getVirtualFile());
        myFixture.getEditor().getCaretModel().moveToOffset(source.getText().indexOf("label()"));
        var marks = myFixture.findGuttersAtCaret();
        GutterMark mark = marks.stream().filter(item -> item.getTooltipText() != null
                && item.getTooltipText().toLowerCase(java.util.Locale.ROOT).contains(verb.toLowerCase(java.util.Locale.ROOT))
                && item.getTooltipText().contains(owner))
                .findFirst().orElseThrow(() -> new AssertionError("Missing native method gutter: "
                        + marks.stream().map(GutterMark::getTooltipText).toList()));
        assertTrue(mark instanceof GutterIconRenderer);
        var renderer = (GutterIconRenderer) mark;
        assertNotNull(renderer.getClickAction());
        var action = renderer.getClickAction();
        var click = new java.awt.event.MouseEvent(myFixture.getEditor().getContentComponent(),
                java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, 1, false);
        action.actionPerformed(AnActionEvent.createFromAnAction(action, click, "test", DataContext.EMPTY_CONTEXT));
        PlatformTestUtil.waitWithEventsDispatching("Native gutter navigation must complete", () -> {
            var selected = FileEditorManager.getInstance(getProject()).getSelectedTextEditor();
            return selected != null && target.getText().equals(selected.getDocument().getText());
        }, 10);
        var selected = FileEditorManager.getInstance(getProject()).getSelectedTextEditor();
        assertNotNull(selected);
        assertEquals("Native gutter must navigate to the declared super method", target.getText(), selected.getDocument().getText());
        assertEquals(target.getText().indexOf("label()"), selected.getCaretModel().getOffset());
    }
}
