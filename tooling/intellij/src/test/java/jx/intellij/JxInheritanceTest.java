package jx.intellij;

import com.intellij.codeInsight.daemon.GutterMark;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.editor.markup.GutterIconRenderer;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.search.searches.ClassInheritorsSearch;
import com.intellij.psi.search.searches.DirectClassInheritorsSearch;
import com.intellij.psi.search.searches.OverridingMethodsSearch;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.PsiTestUtil;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import java.nio.file.Path;
import java.util.List;

/** Differential native hierarchy queries and actual daemon-marker navigation. */
public final class JxInheritanceTest extends LightJavaCodeInsightFixtureTestCase {
    private boolean trusted;
    @Override protected LightProjectDescriptor getProjectDescriptor() { return JAVA_25; }
    @Override protected void setUp() throws Exception {
        super.setUp(); myFixture.setCaresAboutInjection(false);
        trusted = com.intellij.ide.impl.TrustedProjects.isTrusted(getProject());
        com.intellij.ide.impl.TrustedProjects.setTrusted(getProject(), false);
        Path core = Path.of(System.getProperty("jx.repositoryRoot")).resolve("jx-core/target/classes");
        PsiTestUtil.addLibrary(getTestRootDisposable(), getModule(), "jx-core", core.getParent().toString(), core.getFileName().toString());
    }
    @Override protected void tearDown() throws Exception {
        try { com.intellij.ide.impl.TrustedProjects.setTrusted(getProject(), trusted); }
        finally { super.tearDown(); }
    }

    public void testNativeJavaHierarchy() { hierarchy(false, false); }
    public void testJavaBaseFindsJxChildren() { hierarchy(false, true); }
    public void testJxBaseFindsJxChildren() { hierarchy(true, true); }
    public void testJxBaseFindsNativeJavaChildren() { hierarchy(true, false); }

    public void testUnsavedClosedChildAndDeletionInvalidateDiscovery() {
        var pair = pair(true, true, false);
        var other = myFixture.addFileToProject("hierarchy/Other.java", "package hierarchy; public class Other {}");
        var scope = GlobalSearchScope.projectScope(getProject());
        assertEquals(List.of(pair.child()), List.copyOf(DirectClassInheritorsSearch.search(pair.base(), scope).findAll()));
        var document = com.intellij.psi.PsiDocumentManager.getInstance(getProject()).getDocument(pair.childFile());
        String changed = pair.childFile().getText().replace("extends Base", "extends Other");
        com.intellij.openapi.command.WriteCommandAction.runWriteCommandAction(getProject(), () -> document.setText(changed));
        com.intellij.psi.PsiDocumentManager.getInstance(getProject()).commitAllDocuments();
        assertTrue(DirectClassInheritorsSearch.search(declaration(pair.baseFile()), scope).findAll().isEmpty());
        assertEquals(List.of(declaration(pair.childFile())),
                List.copyOf(DirectClassInheritorsSearch.search(declaration(other), scope).findAll()));
        com.intellij.openapi.command.WriteCommandAction.runWriteCommandAction(getProject(), () -> pair.childFile().delete());
        assertTrue(DirectClassInheritorsSearch.search(declaration(other), scope).findAll().isEmpty());
    }

    public void testNativeSealedPermitsDiscovery() { sealed(false); }
    public void testJxSealedPermitsDiscoveryUsesNativeResolver() { sealed(true); }
    private void sealed(boolean jx) {
        var base = myFixture.addFileToProject("sealed/Base." + (jx ? "jx" : "java"),
                "package sealed; public sealed class Base permits Child {}");
        var child = myFixture.addFileToProject("sealed/Child." + (jx ? "jx" : "java"),
                "package sealed; public final class Child extends Base {}");
        assertEquals(List.of(declaration(child)), List.copyOf(DirectClassInheritorsSearch.search(declaration(base),
                GlobalSearchScope.projectScope(getProject())).findAll()));
    }

    public void testNativeAnonymousAndLocalScope() { anonymous(false); }
    public void testJxAnonymousAndLocalScope() { anonymous(true); }
    private void anonymous(boolean jx) {
        var base = myFixture.addFileToProject("local/Base.java", "package local; public class Base {}");
        var child = myFixture.addFileToProject("local/Child." + (jx ? "jx" : "java"), """
                package local;
                public class Child extends Base {
                    Object view() { return %s; }
                    Object create() { class Local extends Base {} return new Base() {}; }
                }
                """.formatted(jx ? "<span>stable</span>" : "null"));
        var java = child instanceof PsiJavaFile direct ? direct : JxJavaProjection.javaFile(child);
        var unnamed = com.intellij.psi.util.PsiTreeUtil.findChildOfType(java, com.intellij.psi.PsiAnonymousClass.class);
        assertNotNull(unnamed);
        var scope = GlobalSearchScope.projectScope(getProject());
        var all = DirectClassInheritorsSearch.search(declaration(base), scope).findAll();
        assertEquals(3, all.size());
        assertTrue(all.contains(unnamed));
        assertEquals(2, DirectClassInheritorsSearch.search(declaration(base), scope, false).findAll().size());
        assertTrue(DirectClassInheritorsSearch.search(unnamed, scope).findAll().isEmpty());
        assertEquals(3, DirectClassInheritorsSearch.search(declaration(base), new com.intellij.psi.search.LocalSearchScope(child)).findAll().size());
        assertTrue(DirectClassInheritorsSearch.search(declaration(base), new com.intellij.psi.search.LocalSearchScope(base)).findAll().isEmpty());
    }

    public void testNestedClassAfterMarkupGutterMapsCopiedIdentifier() {
        var file = myFixture.addFileToProject("hierarchy/Outer.jx", """
                package hierarchy;
                public class Outer {
                    Object view() { return <section><span>before declarations</span></section>; }
                    public static class Base {}
                    Object more() { return <article><span>between declarations</span></article>; }
                    public static class Child extends Base {}
                }
                """);
        navigate(file, "Base {}", file, "Child extends", "subclass");
    }

    public void testNativeJavaOptionDisablesMappedClassMarker() { classOption(true); }
    public void testNativeJavaOptionDisablesJavaClassMarker() { classOption(false); }
    private void classOption(boolean jx) {
        var provider = com.intellij.codeInsight.daemon.LineMarkerProviders.getInstance()
                .allForLanguage(com.intellij.lang.java.JavaLanguage.INSTANCE).stream()
                .filter(com.intellij.codeInsight.daemon.impl.JavaLineMarkerProvider.class::isInstance)
                .map(com.intellij.codeInsight.daemon.impl.JavaLineMarkerProvider.class::cast).findFirst().orElseThrow();
        var option = java.util.Arrays.stream(provider.getOptions()).filter(item -> item.getId().equals("java.overridden"))
                .findFirst().orElseThrow();
        boolean enabled = option.isEnabled();
        try {
            // Configure the native setting before the daemon pass.
            com.intellij.codeInsight.daemon.LineMarkerSettings.getSettings().setEnabled(option, false);
            var pair = pair(jx, jx, false);
            myFixture.configureFromExistingVirtualFile(pair.baseFile().getVirtualFile());
            myFixture.getEditor().getCaretModel().moveToOffset(pair.baseFile().getText().indexOf("Base"));
            assertTrue(myFixture.findGuttersAtCaret().stream()
                    .noneMatch(mark -> mark.getIcon() == com.intellij.icons.AllIcons.Gutter.OverridenMethod));
            if (jx) assertTrue(myFixture.findGuttersAtCaret().stream()
                    .anyMatch(mark -> JxRunLineMarkerProvider.TOOLTIP.equals(mark.getTooltipText())));
        } finally {
            com.intellij.codeInsight.daemon.LineMarkerSettings.getSettings().setEnabled(option, enabled);
        }
    }

    private void hierarchy(boolean baseJx, boolean childJx) {
        var pair = pair(baseJx, childJx, false);
        var grand = myFixture.addFileToProject("hierarchy/Grand." + (childJx ? "jx" : "java"), """
                package hierarchy;
                public class Grand extends Child {}
                """);
        var scope = GlobalSearchScope.projectScope(getProject());
        var direct = DirectClassInheritorsSearch.search(pair.base(), scope).findAll();
        assertEquals("A direct search must return the original declared child", List.of(pair.child()), List.copyOf(direct));
        var descendants = ClassInheritorsSearch.search(pair.base(), scope, true).findAll();
        assertEquals(2, descendants.size());
        assertTrue(descendants.contains(pair.child()));
        assertTrue(descendants.contains(declaration(grand)));
        var method = pair.base().findMethodsByName("label", false)[0];
        var overrides = OverridingMethodsSearch.search(method, scope, true).findAll();
        assertEquals(List.of(pair.child().findMethodsByName("label", false)[0]), List.copyOf(overrides));
    }

    public void testNativeJavaClassGutterNavigates() { classGutter(false, false, false); }
    public void testJavaClassGutterNavigatesToJxChild() { classGutter(false, true, false); }
    public void testJxClassGutterNavigatesToJavaChild() { classGutter(true, false, false); }
    public void testJxClassGutterNavigatesToJxChild() { classGutter(true, true, false); }
    public void testJxInterfaceGutterNavigatesToJxImplementation() { classGutter(true, true, true); }

    private void classGutter(boolean baseJx, boolean childJx, boolean contract) {
        var pair = pair(baseJx, childJx, contract);
        navigate(pair.baseFile(), "Base", pair.childFile(), "Child", contract ? "implement" : "subclass");
    }

    public void testJavaMethodGutterNavigatesToJxImplementation() { methodGutter(false); }
    public void testJxMethodGutterNavigatesToJxImplementation() { methodGutter(true); }
    private void methodGutter(boolean baseJx) {
        var pair = pair(baseJx, true, false);
        navigate(pair.baseFile(), "label()", pair.childFile(), "label()", "overrid");
    }

    private Pair pair(boolean baseJx, boolean childJx, boolean contract) {
        String base = contract ? "package hierarchy; public interface Base { String label(); }" : """
                package hierarchy;
                public class Base {
                    Object view() { return %s; }
                    public String label() { return "base"; }
                }
                """.formatted(baseJx ? "<section><span>base</span></section>" : "null");
        var baseFile = myFixture.addFileToProject("hierarchy/Base." + (baseJx ? "jx" : "java"), base);
        var childFile = myFixture.addFileToProject("hierarchy/Child." + (childJx ? "jx" : "java"), """
                package hierarchy;
                public class Child %s Base {
                    Object childView() { return %s; }
                    @Override public String label() { return "child"; }
                }
                """.formatted(contract ? "implements" : "extends", childJx ? "<article><span>child</span></article>" : "null"));
        var parent = declaration(baseFile);
        var child = declaration(childFile);
        assertTrue("The native Java resolver must establish the relation before testing discovery", child.isInheritor(parent, false));
        return new Pair(baseFile, childFile, parent, child);
    }

    private static PsiClass declaration(PsiFile file) {
        return (file instanceof PsiJavaFile java ? java : JxJavaProjection.javaFile(file)).getClasses()[0];
    }
    private record Pair(PsiFile baseFile, PsiFile childFile, PsiClass base, PsiClass child) {}

    private void navigate(PsiFile source, String from, PsiFile target, String to, String verb) {
        myFixture.configureFromExistingVirtualFile(source.getVirtualFile());
        myFixture.getEditor().getCaretModel().moveToOffset(source.getText().indexOf(from));
        var marks = myFixture.findGuttersAtCaret();
        GutterMark mark = marks.stream().filter(item -> item.getTooltipText() != null
                && item.getTooltipText().toLowerCase(java.util.Locale.ROOT).contains(verb)
                && item.getTooltipText().contains("Child"))
                .findFirst().orElseThrow(() -> new AssertionError("Missing hierarchy gutter: "
                        + marks.stream().map(GutterMark::getTooltipText).toList()));
        var action = ((GutterIconRenderer) mark).getClickAction();
        assertNotNull(action);
        var click = new java.awt.event.MouseEvent(myFixture.getEditor().getContentComponent(),
                java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, 1, false);
        action.actionPerformed(AnActionEvent.createFromAnAction(action, click, "test", DataContext.EMPTY_CONTEXT));
        PlatformTestUtil.waitWithEventsDispatching("Gutter must open the authored target", () -> {
            var selected = FileEditorManager.getInstance(getProject()).getSelectedTextEditor();
            return selected != null && target.getText().equals(selected.getDocument().getText());
        }, 10);
        var selected = FileEditorManager.getInstance(getProject()).getSelectedTextEditor();
        assertEquals(target.getText().indexOf(to), selected.getCaretModel().getOffset());
    }
}
