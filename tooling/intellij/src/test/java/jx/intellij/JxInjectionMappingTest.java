package jx.intellij;

import com.intellij.injected.editor.DocumentWindow;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.PsiTestUtil;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import java.nio.file.Path;

/** Public native injection mappings, independent of the registrar implementation. */
public final class JxInjectionMappingTest extends LightJavaCodeInsightFixtureTestCase {
    @Override protected LightProjectDescriptor getProjectDescriptor() { return JAVA_25; }
    @Override protected void setUp() throws Exception {
        super.setUp(); myFixture.setCaresAboutInjection(false);
        Path core = Path.of(System.getProperty("jx.repositoryRoot")).resolve("jx-core/target/classes");
        PsiTestUtil.addLibrary(getTestRootDisposable(), getModule(), "jx-core", core.getParent().toString(), core.getFileName().toString());
    }

    public void testNativeProjectionPreservesCopiedRangesAndReadOnlyGeneratedGaps() {
        var file = myFixture.addFileToProject("mapping/Screen.jx", """

                  package mapping;
                  import jx.Component;
                  import jx.View;
                  @Component public final class Screen {
                      public record Props(String label) {}
                      public static View render(Props props) {
                          String before = props.label();
                          View result = <section title={before}>{props.label()}<span>stable text</span></section>;
                          return result;
                      }
                  }

                """);
        myFixture.configureFromExistingVirtualFile(file.getVirtualFile());
        var host = JxJavaProjection.host(file);
        assertNotNull(host);
        var generated = JxJavaProjection.getInstance(getProject()).forHost(host).orElseThrow();
        var java = JxJavaProjection.javaFile(file);
        assertNotNull(java);
        var document = PsiDocumentManager.getInstance(getProject()).getDocument(java);
        assertTrue(document instanceof DocumentWindow);
        var window = (DocumentWindow) document;
        assertEquals(generated.javaSource(), window.getText());
        var manager = InjectedLanguageManager.getInstance(getProject());
        int origin = host.getTextRange().getStartOffset();
        int copied = 0, synthetic = 0;
        for (var segment : generated.sourceMap().segments()) {
            if (segment.length() == 0) continue;
            var range = new TextRange(segment.generatedStart(), segment.generatedStart() + segment.length());
            var editable = manager.intersectWithAllEditableFragments(java, range);
            if (segment.linear()) {
                copied++;
                assertEquals(segment.length(), editable.stream().mapToInt(TextRange::getLength).sum());
                assertTrue(editable.stream().allMatch(range::contains));
                assertEquals(new TextRange(origin + segment.sourceStart(), origin + segment.sourceStart() + segment.length()),
                        window.injectedToHost(range));
            } else {
                synthetic++;
                assertTrue("Generated range must not become editable: " + range,
                        editable.stream().allMatch(TextRange::isEmpty));
            }
        }
        assertTrue(copied > 2); assertTrue(synthetic > 2);
        for (var range : window.getHostRanges()) assertTrue("No empty editable shreds", range.getEndOffset() > range.getStartOffset());
        var spanning = new TextRange(generated.javaSource().indexOf("String before"), generated.javaSource().indexOf("return result") + "return result".length());
        var editable = manager.intersectWithAllEditableFragments(java, spanning);
        assertTrue("A Java selection crossing markup cannot authorize the generated gap", editable.stream().mapToInt(TextRange::getLength).sum() < spanning.getLength());
        assertTrue(file.getText().contains("<span>stable text</span>"));
    }
}
