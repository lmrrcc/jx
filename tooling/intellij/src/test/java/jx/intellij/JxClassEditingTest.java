package jx.intellij;

import com.intellij.codeInsight.lookup.Lookup;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.PsiMethod;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.PsiTestUtil;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Actual native Java operations on declared class/context/derived/Presence source. */
public final class JxClassEditingTest extends LightJavaCodeInsightFixtureTestCase {
    private String source;
    private PsiFile authored;
    private boolean trusted;

    @Override protected LightProjectDescriptor getProjectDescriptor() { return JAVA_25; }
    @Override protected void setUp() throws Exception {
        super.setUp(); myFixture.setCaresAboutInjection(false);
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
        assertTrue(Files.isRegularFile(core.resolve("jx/NullableState.class")));
        PsiTestUtil.addLibrary(getTestRootDisposable(), getModule(), "jx-core", core.getParent().toString(), core.getFileName().toString());
        source = Files.readString(repository.resolve("tooling/test-fixtures/classes/EditorClass.jx"));
    }
    @Override protected void tearDown() throws Exception {
        try { com.intellij.ide.impl.TrustedProjects.setTrusted(getProject(), trusted); }
        finally { super.tearDown(); }
    }

    public void testClassContextDerivedAndNullableUseRealJavaPsiAndHaveNoErrors() {
        configure(source, "previousState.count");
        assertTrue(javaElement("previousState.count").getContainingFile() instanceof PsiJavaFile);
        assertMethod("previousState.count", "previousState.".length(), "count", "editor.classes.EditorClass.Model");
        assertMethod("props().label", "props().".length(), "label", "editor.classes.EditorClass.Props");
        assertMethod("theme.get", "theme.".length(), "get", "java.util.function.Supplier");
        assertTrue("Valid declared classes must not inherit synthetic errors: " + authored.getText(),
                myFixture.doHighlighting(HighlightSeverity.ERROR).isEmpty());
    }

    public void testGeneratedTypedBuilderCompletionEditsOnlyAuthoredExpression() {
        configure(source.replace("withCount(1)", "wi"), "statePatch().wi");
        myFixture.getEditor().getCaretModel().moveToOffset(authored.getText().indexOf("statePatch().wi", authored.getText().indexOf("public void change")) + "statePatch().wi".length());
        complete("withCount", "withNote");
        assertTrue(authored.getText(), authored.getText().contains("statePatch().withCount()"));
        assertTrue(authored.getText(), authored.getText().contains("<section title={theme.get()}>"));
        assertFalse(authored.getText(), authored.getText().contains("class StateUpdate"));
    }

    public void testAuthoredJavaAfterExpandedMarkupDoesNotCrashNativeHighlighting() {
        int end = source.lastIndexOf('}');
        String late = source.substring(0, end) + "public String suffix() { return new String(\"late\"); }\n" + source.substring(end);
        configure(late, "String suffix");
        assertTrue("The native host daemon must also handle authored methods after expanded markup",
                myFixture.doHighlighting(HighlightSeverity.ERROR).isEmpty());
    }

    public void testIncompleteClassMarkupRetainsStateAndTypedEventCompletion() {
        String incomplete = source.replace("state().count().toString()", "state().");
        configure(incomplete, "state().");
        myFixture.getEditor().getCaretModel().moveToOffset(authored.getText().indexOf("state().") + "state().".length());
        complete("count", null);
        assertTrue(authored.getText(), authored.getText().contains("state().count()"));
    }

    public void testNativeClassMethodRenameReachesClosedJavaAndMarkupWithoutRenamingText() throws Exception {
        Path fixture = Path.of(System.getProperty("jx.repositoryRoot")).resolve("tooling/test-fixtures/classes");
        PsiFile caller = myFixture.addFileToProject("editor/classes/ClassUsage.java", Files.readString(fixture.resolve("ClassUsage.java")));
        configure(source.replace("{heading}", "{format(heading)} format"), "String format");
        int start=authored.getText().indexOf("String format")+"String ".length();
        myFixture.getEditor().getCaretModel().moveToOffset(start);
        assertTrue(myFixture.getElementAtCaret() instanceof PsiMethod);
        myFixture.renameElementAtCaret("display");
        assertTrue(authored.getText(), authored.getText().contains("String display(String value)"));
        assertTrue(authored.getText(), authored.getText().contains("display(props().label())"));
        assertTrue(authored.getText(), authored.getText().contains("{display(heading)} format"));
        assertTrue(caller.getText(), caller.getText().contains("instance.display(\"Java caller\")"));
        assertFalse(authored.getText(), authored.getText().contains("StateUpdate"));
    }

    public void testNativeClassImportAndInspectionQuickFixPreserveMarkup() {
        configure(source.replace("String heading = format(props().label());", "String heading = format(props().label());\n        ArrayList<String> names = new ArrayList<>();"), "ArrayList");
        var imports=myFixture.getAvailableIntentions();
        var add=imports.stream().filter(action->action.getText().startsWith("Import class")).findFirst()
                .orElseThrow(()->new AssertionError(imports.stream().map(action->action.getText()).toList()));
        myFixture.launchAction(add);
        PsiDocumentManager.getInstance(getProject()).commitAllDocuments();
        assertTrue(authored.getText(), authored.getText().contains("import java.util.ArrayList;"));
        assertTrue(authored.getText(), authored.getText().contains("<section title={theme.get()}>"));
    }

    public void testNativeClassInspectionQuickFixEditsTheOriginalSource() {
        myFixture.enableInspections(new com.siyeh.ig.bugs.StringEqualityInspection());
        configure(source.replace("{heading}", "{props().label() == theme.get()}"), "props().label() ==");
        myFixture.getEditor().getCaretModel().moveToOffset(authored.getText().indexOf("props().label() ==") + "props().label() ".length());
        assertFalse(myFixture.doHighlighting(HighlightSeverity.WARNING).isEmpty());
        var actions=myFixture.getAvailableIntentions();
        var fix=actions.stream().filter(action->action.getText().contains("equals()"))
                .findFirst().orElseThrow(()->new AssertionError(actions.stream().map(action->action.getText()).toList()));
        myFixture.launchAction(fix);
        PsiDocumentManager.getInstance(getProject()).commitAllDocuments();
        assertTrue(authored.getText(),authored.getText().contains("Objects.equals(props().label(), theme.get())"));
        assertTrue(authored.getText(),authored.getText().contains("import java.util.Objects;"));
        assertTrue(authored.getText(),authored.getText().contains("<section title={theme.get()}>"));
    }

    public void testNativeClassRenameUpdatesConstructorSelfTypesAndClosedTagCaller() throws Exception {
        Path fixtures=Path.of(System.getProperty("jx.repositoryRoot")).resolve("tooling/test-fixtures/classes");
        PsiFile consumer=myFixture.addFileToProject("editor/classes/ClassScreen.jx",Files.readString(fixtures.resolve("ClassScreen.jx")));
        PsiFile caller=myFixture.addFileToProject("editor/classes/ClassUsage.java",Files.readString(fixtures.resolve("ClassUsage.java")));
        configure(source,"class EditorClass");
        myFixture.getEditor().getCaretModel().moveToOffset(authored.getText().indexOf("class EditorClass")+"class ".length());
        myFixture.renameElementAtCaret("RenamedClass");
        assertEquals("RenamedClass.jx",authored.getName());
        assertTrue(authored.getText(),authored.getText().contains("extends ClassComponent<RenamedClass.Props, RenamedClass.Model, Void>"));
        assertTrue(authored.getText(),authored.getText().contains("public RenamedClass(Props props, Supplier<String> theme)"));
        assertTrue(consumer.getText(),consumer.getText().contains("<RenamedClass label=\"EditorClass\">EditorClass text</RenamedClass>"));
        assertTrue(caller.getText(),caller.getText().contains("label(RenamedClass instance)"));
        assertFalse(authored.getText(),authored.getText().contains("__JxMetadata"));
    }

    public void testNativeInspectionAndTypeErrorsStayOnAuthoredClassRanges() {
        myFixture.enableInspections(new com.siyeh.ig.bugs.StringEqualityInspection());
        configure(source.replace("{heading}", "{props().label() == theme.get()}").replace("withCount(1)", "withCount(\"wrong-count\")"), "wrong-count");
        int error=authored.getText().indexOf("\"wrong-count\"");
        assertTrue(myFixture.doHighlighting(HighlightSeverity.ERROR).stream().anyMatch(info->
                info.getStartOffset() <= error && info.getEndOffset() >= error+"\"wrong-count\"".length()));
        int warning=authored.getText().indexOf("props().label() == theme.get()");
        assertTrue(myFixture.doHighlighting(HighlightSeverity.WARNING).stream().anyMatch(info->
                info.getStartOffset()<warning+29 && info.getEndOffset()>warning));
    }

    private void configure(String text,String caret) {
        authored=myFixture.addFileToProject("editor/classes/EditorClass.jx",text);
        myFixture.configureFromExistingVirtualFile(authored.getVirtualFile());
        int at=text.indexOf(caret); assertTrue(caret,at>=0);
        myFixture.getEditor().getCaretModel().moveToOffset(at);
    }
    private PsiElement javaElement(String occurrence) {
        PsiElement element=InjectedLanguageManager.getInstance(getProject()).findInjectedElementAt(authored,authored.getText().indexOf(occurrence));
        assertNotNull("Full native Java injection at "+occurrence,element); return element;
    }
    private void assertMethod(String occurrence,int delta,String name,String owner) {
        int at=authored.getText().indexOf(occurrence)+delta;
        PsiElement injected=InjectedLanguageManager.getInstance(getProject()).findInjectedElementAt(authored,at);
        assertNotNull(injected);
        var reference=injected.getContainingFile().findReferenceAt(injected.getTextOffset());
        assertNotNull(reference); assertTrue(reference.resolve() instanceof PsiMethod);
        var method=(PsiMethod)reference.resolve(); assertEquals(name,method.getName());
        assertEquals(owner,method.getContainingClass().getQualifiedName());
    }
    private void complete(String selected,String other) {
        LookupElement[] candidates=myFixture.completeBasic();
        assertNotNull("Native completion list",candidates);
        if(other!=null)assertTrue(Arrays.stream(candidates).anyMatch(item->item.getLookupString().equals(other)));
        LookupElement item=Arrays.stream(candidates).filter(value->value.getLookupString().equals(selected)
                && value.getObject() instanceof PsiMethod).findFirst()
                .orElseThrow(()->new AssertionError(Arrays.stream(candidates).map(value -> value.getLookupString() + ": " + value.getObject().getClass().getName()).toList()));
        assertTrue("Native Java member PSI, not LSP text: " + item.getPsiElement(),
                item.getPsiElement() instanceof com.intellij.psi.PsiMember);
        myFixture.getLookup().setCurrentItem(item); myFixture.finishLookup(Lookup.NORMAL_SELECT_CHAR);
    }
}
