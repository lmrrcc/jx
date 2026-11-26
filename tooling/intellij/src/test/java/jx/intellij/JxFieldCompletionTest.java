package jx.intellij;

import com.intellij.codeInsight.lookup.Lookup;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.openapi.actionSystem.IdeActions;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiField;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiJavaFile;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.PsiTestUtil;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Native field insertion, source ownership and undo at Java/JX fragment boundaries. */
public final class JxFieldCompletionTest extends LightJavaCodeInsightFixtureTestCase {
    private String fixture;
    private boolean trusted;

    @Override protected LightProjectDescriptor getProjectDescriptor() { return JAVA_25; }

    @Override protected void setUp() throws Exception {
        super.setUp();
        myFixture.setCaresAboutInjection(false);
        trusted = com.intellij.ide.impl.TrustedProjects.isTrusted(getProject());
        com.intellij.ide.impl.TrustedProjects.setTrusted(getProject(), false);
        var servers = com.intellij.platform.lsp.api.LspServerManager.getInstance(getProject());
        servers.stopServers(JxLspSupportProvider.class);
        com.intellij.testFramework.PlatformTestUtil.waitWithEventsDispatching("Stop unrelated LSP daemon restarts",
                () -> servers.getServersForProvider(JxLspSupportProvider.class).stream().noneMatch(server ->
                        server.getState() == com.intellij.platform.lsp.api.LspServerState.Initializing
                                || server.getState() == com.intellij.platform.lsp.api.LspServerState.Running), 10);
        Path repository = Path.of(System.getProperty("jx.repositoryRoot"));
        Path core = repository.resolve("jx-core/target/classes");
        assertTrue(Files.isRegularFile(core.resolve("jx/Presence.class")));
        PsiTestUtil.addLibrary(getTestRootDisposable(), getModule(), "jx-core",
                core.getParent().toString(), core.getFileName().toString());
        fixture = Files.readString(repository.resolve("tooling/test-fixtures/classes/EditorClass.jx"));
    }

    @Override protected void tearDown() throws Exception {
        try { com.intellij.ide.impl.TrustedProjects.setTrusted(getProject(), trusted); }
        finally { super.tearDown(); }
    }

    public void testNativeJavaFieldAfterDot() { nativeControl(""); }
    public void testNativeJavaFieldAfterPrefix() { nativeControl("co"); }
    public void testInjectedChildFieldAfterDotPreservesMarkupAndUndo() { child(""); }
    public void testInjectedChildFieldAfterPrefixPreservesMarkupAndUndo() { child("co"); }

    public void testIncompleteChildAtEofDoesNotInsertSyntheticClosingCode() {
        String text = childSource("co");
        int end = text.indexOf("state().co") + "state().co".length();
        assertTrue(end > "state().co".length());
        complete("EditorClass.jx", text.substring(0, end), "co", true);
    }

    private void child(String prefix) {
        complete("EditorClass.jx", childSource(prefix), prefix, true);
    }

    private String childSource(String prefix) {
        String before = "state().count().toString()";
        assertEquals("One selected child expression", fixture.indexOf(before), fixture.lastIndexOf(before));
        assertTrue(fixture.contains(before));
        return fixture.replace(before, "state()." + prefix);
    }

    private void nativeControl(String prefix) {
        complete("EditorClass.java", """
                package editor.classes;
                public final class EditorClass {
                    public record Model(jx.Presence<Integer> count, jx.Presence<String> note) {}
                    Model state() { return null; }
                    String render() { return String.valueOf(state().%s); }
                }
                """.formatted(prefix), prefix, false);
    }

    private void complete(String name, String text, String prefix, boolean injected) {
        PsiFile authored = myFixture.addFileToProject("editor/classes/" + name, text);
        myFixture.configureFromExistingVirtualFile(authored.getVirtualFile());
        int fieldStart = text.indexOf("state().") + "state().".length();
        assertTrue("Selected state expression exists", fieldStart >= "state().".length());
        assertEquals(prefix, text.substring(fieldStart, fieldStart + prefix.length()));
        myFixture.getEditor().getCaretModel().moveToOffset(fieldStart + prefix.length());
        LookupElement[] candidates = myFixture.completeBasic();
        assertNotNull("Native Java lookup must expose record fields separately from accessor methods", candidates);
        LookupElement selected = Arrays.stream(candidates)
                .filter(item -> item.getLookupString().equals("count") && item.getObject() instanceof PsiField)
                .findFirst().orElseThrow(() -> new AssertionError(Arrays.stream(candidates)
                        .map(item -> item.getLookupString() + ":" + item.getObject().getClass().getName()).toList()));
        assertTrue("The selected member is actual native field PSI", selected.getPsiElement() instanceof PsiField);
        PsiField field = (PsiField) selected.getObject();
        assertEquals("editor.classes.EditorClass.Model", field.getContainingClass().getQualifiedName());
        myFixture.getLookup().setCurrentItem(selected);
        myFixture.finishLookup(Lookup.NORMAL_SELECT_CHAR);
        PsiDocumentManager.getInstance(getProject()).commitAllDocuments();
        String expected = text.substring(0, fieldStart) + "count" + text.substring(fieldStart + prefix.length());
        assertEquals("Only the authored field prefix changes; no accessor parentheses or synthetic code", expected, authored.getText());
        assertEquals(expected, myFixture.getEditor().getDocument().getText());

        PsiElement java = injected
                ? InjectedLanguageManager.getInstance(getProject()).findInjectedElementAt(authored, fieldStart)
                : authored.findElementAt(fieldStart);
        assertNotNull("Completed field still has native Java PSI", java);
        assertTrue(java.getContainingFile() instanceof PsiJavaFile);
        var reference = java.getContainingFile().findReferenceAt(java.getTextOffset());
        assertNotNull(reference);
        assertTrue("The completed expression resolves to the field rather than its method", reference.resolve() instanceof PsiField);
        PsiField resolved = (PsiField) reference.resolve();
        assertEquals("count", resolved.getName());
        assertEquals("editor.classes.EditorClass.Model", resolved.getContainingClass().getQualifiedName());

        myFixture.performEditorAction(IdeActions.ACTION_UNDO);
        PsiDocumentManager.getInstance(getProject()).commitAllDocuments();
        assertEquals("One native undo restores the full original source", text, authored.getText());
        myFixture.performEditorAction(IdeActions.ACTION_REDO);
        PsiDocumentManager.getInstance(getProject()).commitAllDocuments();
        assertEquals("One native redo restores only the field completion", expected, authored.getText());
    }
}
