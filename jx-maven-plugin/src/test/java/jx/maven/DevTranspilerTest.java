package jx.maven;

import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DevTranspilerTest {
    @TempDir Path root;

    @Test void realJavaScriptRemainsCorrectAcrossCacheRolloverAndDeletedClasses() throws Exception {
        Path stage = Files.createDirectories(root.resolve("stage"));
        Path classes = Files.createDirectories(root.resolve("classes"));
        Path browser = Files.createDirectories(root.resolve("browser"));
        Path source = root.resolve("Probe.java");
        var compiler = ToolProvider.getSystemJavaCompiler();
        var transpiler = new DevTranspiler();
        var classpath = new ArrayList<Path>(); classpath.add(classes);
        for (String item : System.getProperty("java.class.path").split(File.pathSeparator)) classpath.add(Path.of(item));
        try (var manager = compiler.getStandardFileManager(null, Locale.ROOT, java.nio.charset.StandardCharsets.UTF_8)) {
            for (int generation = 0; generation <= DevTranspiler.MAX_GENERATIONS; generation++) {
                Files.writeString(source, "public class Probe { public static void main(String[] args) { System.out.println(\"Generation " + generation + "\"); } }");
                assertTrue(compiler.getTask(null, manager, null, List.of("--release", "25", "-proc:none", "-d", stage.toString()),
                        null, manager.getJavaFileObjectsFromPaths(List.of(source))).call());
                var changes = DevWorker.synchronizeClasses(stage, classes);
                assertTrue(transpiler.generate(classpath, "Probe", browser, changes));
                assertEquals(generation % DevTranspiler.MAX_GENERATIONS + 1, transpiler.generations());
                if (generation == 0 || generation >= DevTranspiler.MAX_GENERATIONS - 1)
                    assertEquals("Generation " + generation, execute(browser));
            }
            Files.writeString(classes.resolve("Removed.class"), "obsolete");
            var deleted = DevWorker.synchronizeClasses(stage, classes);
            assertTrue(deleted.deleted());
            assertTrue(transpiler.generate(classpath, "Probe", browser, deleted));
            assertEquals(1, transpiler.generations());
            assertEquals("Generation " + DevTranspiler.MAX_GENERATIONS, execute(browser));
        }
    }

    private String execute(Path browser) throws Exception {
        Path module = browser.resolve("application.mjs");
        Files.copy(browser.resolve("application.js"), module, StandardCopyOption.REPLACE_EXISTING);
        Path runner = browser.resolve("run.mjs");
        Files.writeString(runner, "import { main } from './application.mjs'; main([]);\n");
        Path log = browser.resolve("node.log");
        var process = new ProcessBuilder("node", runner.toString()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "Node did not exit");
            assertEquals(0, process.exitValue(), () -> { try { return Files.readString(log); } catch (Exception failure) { return failure.toString(); } });
            return Files.readString(log).strip();
        } finally { if (process.isAlive()) process.destroyForcibly(); }
    }
}
