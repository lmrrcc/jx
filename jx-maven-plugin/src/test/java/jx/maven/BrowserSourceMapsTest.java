package jx.maven;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class BrowserSourceMapsTest {
    @TempDir Path project;
    private static final String SOURCE = """
            package demo;
            class Screen {
                Object render(String text) {
                    return <p>{text}</p>;
                }
            }
            """;

    @Test void composesVerifiedSourceAndPreservesUnrelatedNativeMappings() throws Exception {
        Fixture fixture = fixture();
        compose(fixture.map());
        JsonObject result = JsonParser.parseString(Files.readString(fixture.map())).getAsJsonObject();
        assertEquals("jx-src/Screen.jx", result.getAsJsonArray("sources").get(0).getAsString());
        assertEquals(SOURCE, result.getAsJsonArray("sourcesContent").get(0).getAsString());
        assertEquals("native.js", result.getAsJsonArray("sources").get(1).getAsString());
        assertEquals("native source", result.getAsJsonArray("sourcesContent").get(1).getAsString());
        // The generated static field maps to the authored '<', line4, column15.
        assertEquals("AAGe;ACFf", result.get("mappings").getAsString());
    }

    @Test void rejectsSourceAndJavaDriftAndUnownedPathsBeforePublishing() throws Exception {
        Fixture fixture = fixture();
        String before = Files.readString(fixture.map());
        Files.writeString(project.resolve("src/main/jx/Screen.jx"), SOURCE.replace("<p>", "<b>"));
        assertTrue(assertThrows(IOException.class, () -> compose(fixture.map())).getMessage().contains("Stale"));
        assertEquals(before, Files.readString(fixture.map()));
        Files.writeString(project.resolve("src/main/jx/Screen.jx"), SOURCE);
        JsonObject tampered = JsonParser.parseString(before).getAsJsonObject();
        tampered.getAsJsonArray("sourcesContent").set(0, new com.google.gson.JsonPrimitive("stale Java"));
        Files.writeString(fixture.map(), tampered.toString());
        assertTrue(assertThrows(IOException.class, () -> compose(fixture.map())).getMessage().contains("Stale TeaVM"));
        Files.writeString(fixture.map(), before);
        Path metadata = project.resolve("target/jx/main/demo/Screen.jxmap");
        String map = Files.readString(metadata);
        String escaped = project.resolve("secret.jx").toUri() + map.substring(map.indexOf('\n'));
        Files.writeString(metadata, escaped);
        Path debug = project.resolve("target/jx/main/demo/Screen.jxdebug");
        Files.writeString(debug, Files.readString(debug).replace(GenerationService.hash(map), GenerationService.hash(escaped)));
        assertTrue(assertThrows(IOException.class, () -> compose(fixture.map())).getMessage().contains("escapes"));
    }

    @Test void rejectsChangedValidAnchorWithoutChangingPublishedMap() throws Exception {
        Fixture fixture = fixture();
        String before = Files.readString(fixture.map());
        Path metadata = project.resolve("target/jx/main/demo/Screen.jxmap");
        String original = Files.readString(metadata);
        String[] rows = original.split("\n", -1);
        boolean changed = false;
        for (int index = 2; index < rows.length; index++) {
            String[] fields = rows[index].split("\t", -1);
            if (fields.length == 4 && fields[3].equals("false")) {
                fields[2] = Integer.toString(SOURCE.indexOf("class Screen"));
                rows[index] = String.join("\t", fields); changed = true; break;
            }
        }
        assertTrue(changed);
        Files.writeString(metadata, String.join("\n", rows));
        assertTrue(assertThrows(IOException.class, () -> compose(fixture.map())).getMessage().contains("source-map bytes"));
        assertEquals(before, Files.readString(fixture.map()));
    }

    @Test void absentLegacyMetadataRetainsMapButMalformedPresentMetadataFails() throws Exception {
        Fixture fixture = fixture();
        Path debug = project.resolve("target/jx/main/demo/Screen.jxdebug");
        Files.writeString(debug, "unrecognized");
        assertThrows(IOException.class, () -> compose(fixture.map()));
        Files.delete(debug);
        String before = Files.readString(fixture.map());
        compose(fixture.map());
        assertEquals(before, Files.readString(fixture.map()));
    }

    @Test void rejectsInvalidVlqRangesAndDeepJson() throws Exception {
        var none = new BrowserSourceMaps.Owned[1];
        for (String invalid : List.of("AA", "AAA", "AAAAAA", "g", "!", "ADAA", "AADA", "AAAD", "ggggggggA"))
            assertThrows(IOException.class, () -> BrowserSourceMaps.rewrite(invalid, none, 0), invalid);
        assertEquals("AAAA;AACA,A", BrowserSourceMaps.rewrite("AAAA;AACA,A", none, 0));
        Fixture fixture = fixture();
        Files.writeString(fixture.map(), "[".repeat(10) + "0" + "]".repeat(10));
        assertThrows(IOException.class, () -> compose(fixture.map()));
    }

    private Fixture fixture() throws Exception {
        Path source = project.resolve("src/main/jx/Screen.jx");
        Files.createDirectories(source.getParent()); Files.writeString(source, SOURCE);
        var generated = new GenerationService().generate(source.getParent(), List.of(),
                project.resolve("target/generated-sources/jx"), project.resolve("target/jx/main"),
                project.resolve("target/classes")).compilation().generatedSources().getFirst();
        String java = generated.javaSource();
        int field = java.indexOf("static final jx.spi.SourceSite site0");
        int line = (int) java.substring(0, field).chars().filter(value -> value == '\n').count();
        JsonObject object = new JsonObject(); object.addProperty("version", 3);
        var sources = new JsonArray(); sources.add("../browser/src/demo/Screen.java"); sources.add("native.js"); object.add("sources", sources);
        var contents = new JsonArray(); contents.add(java); contents.add("native source"); object.add("sourcesContent", contents);
        object.add("names", new JsonArray());
        // Second source has original line1/column0; it must stay unchanged after
        // rewriting the previous generated-Java position to .jx line3/column15.
        object.addProperty("mappings", "AA" + vlq(line) + "A;AC" + vlq(1 - line) + "A");
        Path target = project.resolve("application.js.map"); Files.writeString(target, object.toString());
        return new Fixture(target);
    }

    private void compose(Path map) throws IOException {
        BrowserSourceMaps.compose(map, project.resolve("src/main/jx"), project.resolve("target/generated-sources/jx"),
                project.resolve("target/jx/main"));
    }

    private static String vlq(int number) {
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        long value = number < 0 ? -(long) number * 2 + 1 : (long) number * 2;
        StringBuilder result = new StringBuilder();
        do { int digit = (int) value % 32; value /= 32; result.append(alphabet.charAt(value == 0 ? digit : digit + 32)); }
        while (value != 0);
        return result.toString();
    }

    private record Fixture(Path map) {}
}
