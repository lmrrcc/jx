package jx.intellij;

import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.PsiClass;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.search.searches.DirectClassInheritorsSearch;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import com.intellij.testFramework.PsiTestUtil;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Measures completed native queries and actual candidate-file scans, not a wall-time budget. */
public final class JxIncrementalHierarchyTest extends LightJavaCodeInsightFixtureTestCase {
    private boolean trusted;
    private final List<String> scanned = new ArrayList<>();
    @Override protected LightProjectDescriptor getProjectDescriptor() { return JAVA_25; }
    @Override protected void setUp() throws Exception {
        super.setUp(); myFixture.setCaresAboutInjection(false);
        trusted = com.intellij.ide.impl.TrustedProjects.isTrusted(getProject());
        com.intellij.ide.impl.TrustedProjects.setTrusted(getProject(), false);
        Path core = Path.of(System.getProperty("jx.repositoryRoot")).resolve("jx-core/target/classes");
        PsiTestUtil.addLibrary(getTestRootDisposable(), getModule(), "jx-core", core.getParent().toString(), core.getFileName().toString());
        JxDirectInheritorsSearch.observeScans(getProject(), file -> scanned.add(file.getPath()));
    }
    @Override protected void tearDown() throws Exception {
        try {
            JxDirectInheritorsSearch.observeScans(getProject(), null);
            com.intellij.ide.impl.TrustedProjects.setTrusted(getProject(), trusted);
        } finally { super.tearDown(); }
    }

    public void testUnrelatedJavaEditDoesNotScanJxCandidates() throws Exception { changes(false); }
    public void testOneUnsavedJxEditUpdatesOnlyItsCandidates() throws Exception { changes(true); }

    public void testJavaResolutionChangeDoesNotReuseOldRelationshipsOrScanJx() {
        var base = myFixture.addFileToProject("first/Base.java", "package first; public class Base {}");
        var child = myFixture.addFileToProject("use/Child.jx", "package use; import first.Base; public class Child extends Base {}");
        myFixture.addFileToProject("use/Other.jx", "package use; public class Other {}");
        assertEquals(List.of(declaration(child)), children(base));
        assertEquals(2, scanned.size());
        scanned.clear();
        edit(base, "package second; public class Base {}");
        assertFalse(declaration(child).isInheritor(declaration(base), false));
        assertTrue(children(base).isEmpty());
        assertTrue("Java resolution changes must not rebuild lexical JX summaries", scanned.isEmpty());
        edit(base, "package first; public class Base {}");
        assertTrue(declaration(child).isInheritor(declaration(base), false));
        assertEquals(List.of(declaration(child)), children(base));
        assertTrue(scanned.isEmpty());
    }

    public void testRenameDeleteAndNewFileDoNotRescanUnchangedFiles() {
        var base = myFixture.addFileToProject("change/Base.java", "package change; public class Base {}");
        var child = myFixture.addFileToProject("change/Child.jx", "package change; public class Child extends Base {}");
        myFixture.addFileToProject("change/Other.jx", "package change; public class Other {}");
        assertEquals(List.of(declaration(child)), children(base));
        scanned.clear();
        WriteCommandAction.runWriteCommandAction(getProject(), () -> { child.setName("Renamed.jx"); });
        edit(child, "package change; public class Renamed extends Base {}");
        assertEquals(List.of(declaration(child)), children(base));
        assertEquals(List.of(child.getVirtualFile().getPath()), scanned);
        scanned.clear();
        WriteCommandAction.runWriteCommandAction(getProject(), child::delete);
        assertTrue(children(base).isEmpty());
        assertTrue("Deleting a candidate prunes its summary without reparsing its neighbours", scanned.isEmpty());
        var added = myFixture.addFileToProject("change/Added.jx", "package change; public class Added extends Base {}");
        assertEquals(List.of(declaration(added)), children(base));
        assertEquals(List.of(added.getVirtualFile().getPath()), scanned);
    }

    public void testCancelledSummaryRebuildDoesNotPublishPartialMembership() {
        var base = myFixture.addFileToProject("cancel/Base.java", "package cancel; public class Base {}");
        var child = myFixture.addFileToProject("cancel/Child.jx", "package cancel; public class Child {}");
        myFixture.addFileToProject("cancel/Other.jx", "package cancel; public class Other {}");
        assertTrue(children(base).isEmpty());
        edit(child, "package cancel; public class Child extends Base {}");
        JxDirectInheritorsSearch.observeScans(getProject(), file -> { throw new com.intellij.openapi.progress.ProcessCanceledException(); });
        try {
            children(base); fail("Cancelled candidate maintenance must propagate cancellation");
        } catch (com.intellij.openapi.progress.ProcessCanceledException expected) {
            // The next real query must retry the changed file and return its original PSI.
        } finally { JxDirectInheritorsSearch.observeScans(getProject(), file -> scanned.add(file.getPath())); }
        scanned.clear();
        assertEquals(List.of(declaration(child)), children(base));
        assertEquals(List.of(child.getVirtualFile().getPath()), scanned);
    }

    public void testIndexingModeDeclinesQueriesAndRefreshesChangedSourceOnReturn() {
        var base = myFixture.addFileToProject("indexing/Base.java", "package indexing; public class Base {}");
        var child = myFixture.addFileToProject("indexing/Child.jx", "package indexing; public class Child {}");
        myFixture.addFileToProject("indexing/Other.jx", "package indexing; public class Other {}");
        assertTrue(children(base).isEmpty());
        scanned.clear();
        var parameters = new DirectClassInheritorsSearch.SearchParameters(declaration(base), GlobalSearchScope.projectScope(getProject()));
        com.intellij.testFramework.DumbModeTestUtils.runInDumbModeSynchronously(getProject(), () -> {
            edit(child, "package indexing; public class Child extends Base {}");
            assertTrue(new JxDirectInheritorsSearch().execute(parameters, candidate -> {
                fail("JX must not contribute index-dependent results while indexing"); return false;
            }));
            assertTrue(scanned.isEmpty());
        });
        assertEquals(List.of(declaration(child)), children(base));
        assertEquals(List.of(child.getVirtualFile().getPath()), scanned);
    }

    private List<PsiClass> children(PsiFile base) {
        return List.copyOf(DirectClassInheritorsSearch.search(declaration(base), GlobalSearchScope.projectScope(getProject())).findAll());
    }

    private static PsiClass declaration(PsiFile file) {
        return (file instanceof PsiJavaFile java ? java : JxJavaProjection.javaFile(file)).getClasses()[0];
    }

    private void edit(PsiFile file, String source) {
        var document = PsiDocumentManager.getInstance(getProject()).getDocument(file);
        WriteCommandAction.runWriteCommandAction(getProject(), () -> document.setText(source));
        PsiDocumentManager.getInstance(getProject()).commitAllDocuments();
    }

    private void changes(boolean jx) throws Exception {
        var app = new JxScaleFixture(myFixture);
        var base = (PsiJavaFile) myFixture.addFileToProject("app/src/main/java/scale/Base.java", "package scale; public class Base {}");
        var child = (PsiJavaFile) myFixture.addFileToProject("app/src/main/java/scale/Child.java", "package scale; public class Child extends Base {}");
        var scope = GlobalSearchScope.projectScope(getProject());
        assertEquals(List.of(child.getClasses()[0]), List.copyOf(DirectClassInheritorsSearch.search(base.getClasses()[0], scope).findAll()));
        assertEquals("Warm the full candidate set before editing", 100, scanned.size());
        var rows = new ArrayList<String>(); rows.add("operation\tsample\tnanoseconds\tscanned_files\tresults");
        var observed = new ArrayList<List<String>>();
        PsiFile edited = jx ? app.pages.getFirst() : app.caller;
        String original = edited.getText();
        for (int index = 0; index < 5; index++) {
            String text = jx ? original.replace("class Page0 {", "class Page0 extends scale.Base {")
                    .replace("Sample-000", "Changed-" + index) : original.replace("return \"Counter\"", "return \"Changed-" + index + "\"");
            var document = PsiDocumentManager.getInstance(getProject()).getDocument(edited);
            WriteCommandAction.runWriteCommandAction(getProject(), () -> document.setText(text));
            PsiDocumentManager.getInstance(getProject()).commitAllDocuments();
            scanned.clear();
            long start = System.nanoTime();
            var result = DirectClassInheritorsSearch.search(base.getClasses()[0], scope).findAll();
            long elapsed = System.nanoTime() - start;
            assertTrue(result.contains(child.getClasses()[0]));
            if (jx) assertTrue(result.contains(JxJavaProjection.javaFile(edited).getClasses()[0]));
            assertEquals(jx ? 2 : 1, result.size());
            rows.add((jx ? "one-unsaved-jx-edit" : "unrelated-java-edit") + "\t" + index + "\t" + elapsed + "\t" + scanned.size() + "\t" + result.size());
            observed.add(List.copyOf(scanned));
        }
        var directory = Path.of(System.getProperty("jx.repositoryRoot"), "tooling/intellij/build/reports/incremental-hierarchy");
        Files.createDirectories(directory);
        Files.write(directory.resolve(jx ? "jx-edits.tsv" : "java-edits.tsv"), rows);
        for (var sample : observed) assertEquals("Unchanged JX files must not be rescanned after any single committed editor change",
                jx ? List.of(edited.getVirtualFile().getPath()) : List.of(), sample);
    }
}
