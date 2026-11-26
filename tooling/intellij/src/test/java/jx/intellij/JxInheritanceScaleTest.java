package jx.intellij;

import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.search.searches.DirectClassInheritorsSearch;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.PsiTestUtil;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

/** Same working query on 100 components before/after the extension; no GA latency budget. */
public final class JxInheritanceScaleTest extends LightJavaCodeInsightFixtureTestCase {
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

    public void testHundredComponentsHierarchyQueryAndMappingCost() throws Exception {
        var app = new JxScaleFixture(myFixture);
        var base = (PsiJavaFile) myFixture.addFileToProject("app/src/main/java/scale/Base.java",
                "package scale; public class Base { public String label() { return \"base\"; } }");
        var child = (PsiJavaFile) myFixture.addFileToProject("app/src/main/java/scale/Child.java",
                "package scale; public class Child extends Base { @Override public String label() { return \"child\"; } }");
        assertEquals(100, JxJavaProjection.getInstance(getProject()).snapshot().generated().size());
        myFixture.configureFromExistingVirtualFile(app.counter.getVirtualFile());
        var rows = new ArrayList<String>();
        rows.add("operation\tsample\tnanoseconds\tresults");
        var scope = GlobalSearchScope.projectScope(getProject());
        for (int i = -3; i < 30; i++) {
            long start = System.nanoTime();
            var result = DirectClassInheritorsSearch.search(base.getClasses()[0], scope).findAll();
            long elapsed = System.nanoTime() - start;
            assertEquals(java.util.List.of(child.getClasses()[0]), java.util.List.copyOf(result));
            if (i == -3) rows.add("first-native-query-after-project-projection\t0\t" + elapsed + "\t" + result.size());
            if (i >= 0) rows.add("native-query-with-100-jx-components\t" + i + "\t" + elapsed + "\t" + result.size());
        }
        var authoredChild = myFixture.addFileToProject("app/src/main/jx/scale/AuthoredChild.jx", """
                package scale;
                public class AuthoredChild extends Base {
                    Object view() { return <span>child</span>; }
                    @Override public String label() { return "authored"; }
                }
                """);
        for (int i = -3; i < 30; i++) {
            long start = System.nanoTime();
            var result = DirectClassInheritorsSearch.search(base.getClasses()[0], scope).findAll();
            long elapsed = System.nanoTime() - start;
            assertEquals(2, result.size());
            assertTrue(result.contains(child.getClasses()[0]));
            assertTrue(result.contains(JxJavaProjection.javaFile(authoredChild).getClasses()[0]));
            if (i == -3) rows.add("first-query-after-adding-jx-inheritor\t0\t" + elapsed + "\t2");
            if (i >= 0) rows.add("native-query-with-100-components-and-jx-inheritor\t" + i + "\t" + elapsed + "\t2");
        }
        for (int i = -3; i < 30; i++) {
            long start = System.nanoTime();
            var projection = JxSourceNavigation.view(app.counter).orElseThrow();
            var identifier = projection.javaFile().getClasses()[0].getNameIdentifier();
            var mapped = projection.copied(identifier).orElseThrow();
            long elapsed = System.nanoTime() - start;
            assertEquals("Counter", app.counter.getText().substring(mapped.getStartOffset(), mapped.getEndOffset()));
            if (i >= 0) rows.add("exact-source-mapping-with-100-jx-components\t" + i + "\t" + elapsed + "\t1");
        }
        Path directory = Path.of(System.getProperty("jx.repositoryRoot"), "tooling/intellij/build/reports/inheritance-scale");
        Files.createDirectories(directory);
        Files.write(directory.resolve("latency.tsv"), rows);
        Files.writeString(directory.resolve("environment.txt"), "components=100\nwarmups=3\nsamples=30\njava="
                + System.getProperty("java.runtime.version") + "\nos=" + System.getProperty("os.name")
                + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch") + "\n");
    }
}
