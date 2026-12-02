package jx.maven;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.ArrayList;
import jx.compiler.ComponentMetadata;
import jx.compiler.Compilation;
import jx.compiler.JxCompiler;
import jx.compiler.SourceFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class BrowserBootstrapTest {
    @TempDir Path directory;
    private final BrowserBootstrap bootstrap = new BrowserBootstrap();
    private static final Compilation EMPTY = new Compilation(List.of(), List.of(), List.of());
    private Path output() { return directory.resolve("generated/jx/generated/BrowserEntry.java"); }
    private Path manifest() { return directory.resolve("metadata/browser-bootstrap.txt"); }
    private void generate(Compilation compilation, String main, List<String> extra) throws IOException {
        bootstrap.generate(compilation, main, extra, directory.resolve("generated"),
                directory.resolve("metadata"), directory.resolve("classes"));
    }

    @Test void discoversOnlyCheckpointedClassesAndIncludesTypedExternalDeclarations() throws Exception {
        var compiled = new JxCompiler().compile(List.of(new SourceFile(directory.resolve("Panel.jx"), """
                package demo;
                @jx.Component public final class Panel extends jx.ClassComponent<Panel.Props,Panel.Model,Void> {
                    public record Props() {}
                    public record Model(int count) {}
                    public static final jx.ClassComponentType.Checkpoint<Model> stateCheckpoint = codecs.Counter.VALUE;
                    public Panel(Props props) { super(props, new Model(0)); }
                    public jx.View render() { return <p>{state().count()}</p>; }
                }
                """), new SourceFile(directory.resolve("Other.jx"), """
                package demo;
                @jx.Component public final class Other { public static jx.View render() { return <p/>; } }
                """)));
        assertTrue(compiled.successful(), compiled.diagnostics().toString());
        // A dependency index can carry checkpoint metadata; it is not an authored source
        // and must not initialize library descriptors implicitly during preflight.
        var panel = compiled.components().stream().filter(component -> component.simpleName().equals("Panel")).findFirst().orElseThrow();
        var components = new ArrayList<>(compiled.components());
        components.add(new ComponentMetadata("library.Indexed", "Indexed", "library", List.of(), true,
                panel.props(), directory.resolve("dependency.jar"), panel.declaration(), -1,
                panel.memo(), panel.propsTypeParameters(), panel.classSpec()));
        compiled = new Compilation(compiled.generatedSources(), components, compiled.diagnostics());
        generate(compiled, "demo.Main", List.of("library.Types.COUNTER"));
        String source = Files.readString(output());
        assertTrue(source.contains("java.util.List.of(demo.Panel.JX, library.Types.COUNTER)"));
        assertFalse(source.contains("Other.JX"));
        assertFalse(source.contains("Indexed.JX"));
        assertEquals(1, source.split("demo.Main", -1).length - 1);
        assertTrue(source.contains("public static void main(String[] arguments) { demo.Main.main(arguments); }"));
        Compilation finalCompiled = compiled;
        assertThrows(IllegalArgumentException.class, () -> generate(finalCompiled, "demo.Main", List.of("demo.Panel.JX")));
        assertEquals(source, Files.readString(output()));
    }

    @Test void preservesTimestampsAndRemovesOnlyProvenOwnedClassesWhenDisabled() throws Exception {
        generate(EMPTY, "demo.Main", List.of());
        FileTime stamp = FileTime.fromMillis(1700000000000L);
        Files.setLastModifiedTime(output(), stamp);
        generate(EMPTY, "demo.Main", List.of());
        assertEquals(stamp, Files.getLastModifiedTime(output()));
        Path classes = directory.resolve("classes/jx/generated");
        Files.createDirectories(classes);
        java.lang.classfile.ClassFile.of().buildTo(classes.resolve("BrowserEntry.class"),
                java.lang.constant.ClassDesc.of("jx.generated.BrowserEntry"), builder ->
                    builder.with(java.lang.classfile.attribute.SourceFileAttribute.of("BrowserEntry.java")));
        java.lang.classfile.ClassFile.of().buildTo(classes.resolve("BrowserEntry$Handwritten.class"),
                java.lang.constant.ClassDesc.of("jx.generated.BrowserEntry$Handwritten"), builder ->
                    builder.with(java.lang.classfile.attribute.SourceFileAttribute.of("BrowserEntry$Handwritten.java")));
        generate(EMPTY, null, List.of());
        assertFalse(Files.exists(output()));
        assertFalse(Files.exists(manifest()));
        assertFalse(Files.exists(classes.resolve("BrowserEntry.class")));
        assertTrue(Files.exists(classes.resolve("BrowserEntry$Handwritten.class")));
    }

    @Test void rejectsInvalidConfigAndUnownedOrSymlinkedTargetsBeforeWriting() throws Exception {
        for (String name : List.of("demo.Main()", "demo.Main;", "java.class", "", BrowserBootstrap.ENTRY))
            assertThrows(IllegalArgumentException.class, () -> generate(EMPTY, name, List.of()));
        for (String field : List.of("demo.Type.value()", "demo.Type;", "int", "FIELD"))
            assertThrows(IllegalArgumentException.class, () -> generate(EMPTY, "demo.Main", List.of(field)));
        assertThrows(IllegalArgumentException.class, () -> generate(EMPTY, null, List.of("demo.Type.VALUE")));
        assertFalse(Files.exists(output()));
        Files.createDirectories(output().getParent());
        Files.writeString(output(), "handwritten");
        assertThrows(IOException.class, () -> generate(EMPTY, "demo.Main", List.of()));
        assertEquals("handwritten", Files.readString(output()));
        Files.delete(output());
        Path outside = directory.resolve("outside.java");
        Files.writeString(outside, "unrelated");
        Files.createSymbolicLink(output(), outside);
        assertThrows(IOException.class, () -> generate(EMPTY, "demo.Main", List.of()));
        assertEquals("unrelated", Files.readString(outside));
    }

    @Test void oversizedOrCorruptManifestFailsBeforeReplacingOrDeletingOwnedOutputs() throws Exception {
        generate(EMPTY, "demo.Main", List.of());
        String source = Files.readString(output());
        Path classes = directory.resolve("classes/jx/generated");
        Files.createDirectories(classes);
        Path artifact = classes.resolve("BrowserEntry.class");
        java.lang.classfile.ClassFile.of().buildTo(artifact,
                java.lang.constant.ClassDesc.of("jx.generated.BrowserEntry"), builder ->
                    builder.with(java.lang.classfile.attribute.SourceFileAttribute.of("BrowserEntry.java")));
        byte[] bytes = Files.readAllBytes(artifact);
        String valid = Files.readString(manifest());
        for (String invalid : List.of("x".repeat(1048576), valid.replace("v1", "v2"))) {
            Files.writeString(manifest(), invalid);
            assertThrows(IOException.class, () -> generate(EMPTY, "demo.Other", List.of()));
            assertThrows(IOException.class, () -> generate(EMPTY, null, List.of()));
            assertEquals(source, Files.readString(output()));
            assertArrayEquals(bytes, Files.readAllBytes(artifact));
        }
    }
}
