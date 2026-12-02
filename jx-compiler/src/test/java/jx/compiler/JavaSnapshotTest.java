package jx.compiler;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class JavaSnapshotTest {
    @TempDir Path root;
    @Test void ordinaryJavaSnapshotsCompileTogetherAndDiagnosticsUseTheirTextWithoutSaving() throws Exception {
        Path helper = root.resolve("Helper.java"), app = root.resolve("App.java");
        Files.writeString(helper, "class Helper { static int value() { return 1; } }");
        var compiler = new JxCompiler();
        var empty = compiler.compile(List.of(), List.of());
        var helperSnapshot = new SourceFile(helper, "class Helper { static String value() { return \"unsaved\"; } }");
        var appSnapshot = new SourceFile(app, "class App { String value = Helper.value(); }");
        try (var manager = ToolProvider.getSystemJavaCompiler().getStandardFileManager(null, Locale.ROOT, StandardCharsets.UTF_8)) {
            var valid = compiler.checkSnapshots(empty, List.of(helperSnapshot, appSnapshot), List.of(), root.resolve("classes"), manager);
            assertTrue(valid.isEmpty(), valid.toString());
            assertTrue(Files.isRegularFile(root.resolve("classes/App.class")));
            assertFalse(Files.exists(app)); assertTrue(Files.readString(helper).contains("static int"));
            var broken = new SourceFile(app, "class App { int value = Helper.value(); }");
            var invalid = compiler.checkSnapshots(empty, List.of(helperSnapshot, broken), List.of(), root.resolve("classes"), manager);
            assertEquals(1, invalid.size());
            assertEquals(app.toAbsolutePath(), invalid.getFirst().source());
            assertTrue(broken.content().substring(invalid.getFirst().span().start(), invalid.getFirst().span().end()).contains("Helper.value"));
            assertThrows(IllegalArgumentException.class, () -> compiler.checkSnapshots(empty, List.of(helperSnapshot, helperSnapshot),
                    List.of(), root.resolve("classes"), manager));
        }
    }
}
