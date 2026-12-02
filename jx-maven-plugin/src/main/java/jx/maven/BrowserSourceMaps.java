package jx.maven;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import jx.compiler.SourceMap;

/** Composes only hash-verified project-owned Java/JX source mappings. Unrelated
 * Java/dependency mappings retain their original coordinates and source content. */
final class BrowserSourceMaps {
    private static final int MAX_MAP = 64 * 1024 * 1024;
    private static final int MAX_SOURCE = 16 * 1024 * 1024;
    private static final int MAX_FILES = 4096;
    private static final int MAX_SEGMENTS = 2_000_000;
    private static final String BASE64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

    private BrowserSourceMaps() {}

    static void compose(Path mapFile, Path sourceRoot, Path generatedRoot, Path metadataRoot) throws IOException {
        Path manifest = metadataRoot.resolve("outputs.tsv");
        if (!Files.exists(manifest)) return; // Old/manual Java projects keep their original map.
        List<Owned> owned = readOwned(manifest, sourceRoot, generatedRoot, metadataRoot);
        if (owned.isEmpty()) return;
        JsonObject map;
        try (var reader = new com.google.gson.stream.JsonReader(new java.io.StringReader(read(mapFile, MAX_MAP)))) {
            reader.setStrictness(com.google.gson.Strictness.STRICT);
            reader.setNestingLimit(8);
            map = JsonParser.parseReader(reader).getAsJsonObject();
            if (reader.peek() != com.google.gson.stream.JsonToken.END_DOCUMENT)
                throw new IOException("Trailing browser source-map data");
        }
        catch (RuntimeException failure) { throw new IOException("Invalid browser source map", failure); }
        if (!map.has("version") || !map.get("version").isJsonPrimitive()
                || !map.get("version").getAsJsonPrimitive().isNumber()
                || !map.get("version").getAsString().equals("3") || map.has("sections"))
            throw new IOException("Expected a flat version-3 browser source map");
        JsonArray sources = array(map, "sources"), names = array(map, "names");
        if (sources.size() > 65_536) throw new IOException("Browser source map exceeds 65536 sources");
        JsonArray contents = map.has("sourcesContent") ? array(map, "sourcesContent") : null;
        if (contents != null && contents.size() != sources.size()) throw new IOException("Invalid sourcesContent count");
        Owned[] remap = new Owned[sources.size()];
        long contentBudget = 0;
        for (int index = 0; index < sources.size(); index++) {
            String name = string(sources.get(index), "source").replace('\\', '/');
            for (Owned candidate : owned) {
                if (!name.equals(candidate.javaPath()) && !name.endsWith("/" + candidate.javaPath())) continue;
                if (remap[index] != null) throw new IOException("Ambiguous project Java source: " + name);
                if (contents == null || contents.get(index).isJsonNull())
                    throw new IOException("JX source attribution requires TeaVM sourceFilesCopied and sourceMapsGenerated: " + name);
                String java = string(contents.get(index), "source content");
                if (!java.equals(candidate.java())) throw new IOException("Stale TeaVM Java source content: " + name);
                contentBudget += candidate.source().length();
                if (contentBudget > MAX_MAP) throw new IOException("JX source content exceeds 64 Mi UTF-16 units");
                remap[index] = candidate;
                sources.set(index, new com.google.gson.JsonPrimitive("jx-src/" + candidate.sourcePath()));
                contents.set(index, new com.google.gson.JsonPrimitive(candidate.source()));
            }
        }
        String mappings = string(map.get("mappings"), "mappings");
        map.addProperty("mappings", rewrite(mappings, remap, names.size()));
        String output = map.toString();
        if (output.length() > MAX_MAP) throw new IOException("Composed browser source map exceeds 64 Mi UTF-16 units");
        Files.writeString(mapFile, output, StandardCharsets.UTF_8);
    }

    private static List<Owned> readOwned(Path manifest, Path sourceRoot, Path generatedRoot, Path metadataRoot) throws IOException {
        String[] rows = read(manifest, MAX_SOURCE).split("\n", -1);
        if (rows.length == 0 || !rows[0].equals("jx-outputs-v1") || rows.length > MAX_FILES + 2)
            throw new IOException("Invalid/bounded JX generated-source ownership manifest");
        var result = new ArrayList<Owned>();
        long budget = 0;
        for (int index = 1; index < rows.length; index++) {
            if (rows[index].isEmpty() && index == rows.length - 1) continue;
            String[] fields = rows[index].split("\t", -1);
            if (fields.length != 2) throw new IOException("Malformed generated-source ownership row");
            Path relative = Path.of(fields[0]);
            if (relative.isAbsolute() || !relative.normalize().equals(relative) || relative.startsWith("..")
                    || !fields[0].endsWith(".java")) throw new IOException("Unsafe generated-source ownership path");
            String base = fields[0].substring(0, fields[0].length() - 5);
            Path debug = safe(metadataRoot, Path.of(base + ".jxdebug"));
            if (!Files.exists(debug)) continue; // Old producer metadata is an explicit diagnostic fallback.
            String[] hashes = read(debug, 207).split("\n");
            if (hashes.length != 4 || !hashes[0].equals("jx-debug-v2")
                    || !hashes[1].matches("[0-9a-f]{64}") || !hashes[2].matches("[0-9a-f]{64}")
                    || !hashes[3].matches("[0-9a-f]{64}"))
                throw new IOException("Invalid JX debug-source hash metadata: " + relative);
            String serialized = read(safe(metadataRoot, Path.of(base + ".jxmap")), MAX_SOURCE);
            if (!GenerationService.hash(serialized).equals(hashes[3]))
                throw new IOException("Stale JX source-map bytes: " + relative);
            String[] lines = serialized.split("\n");
            if (lines.length < 2) throw new IOException("Truncated JX source map: " + relative);
            Path source;
            try { source = Path.of(URI.create(lines[0])).toAbsolutePath().normalize(); }
            catch (RuntimeException failure) { throw new IOException("Invalid owned JX source URI", failure); }
            Path root = sourceRoot.toAbsolutePath().normalize();
            if (!source.startsWith(root) || !source.toRealPath().startsWith(root.toRealPath()))
                throw new IOException("JX debug source escapes its configured source root");
            String authored = read(source, MAX_SOURCE);
            String java = read(safe(generatedRoot, relative), MAX_SOURCE);
            budget += authored.length() + java.length() + serialized.length();
            if (budget > MAX_MAP) throw new IOException("JX debug inputs exceed 64 Mi UTF-16 units");
            if (!GenerationService.hash(authored).equals(hashes[1]) || !GenerationService.hash(java).equals(hashes[2]))
                throw new IOException("Stale generated JX source/debug metadata: " + relative);
            SourceMap mapping = parseMap(lines, authored.length(), java.length());
            result.add(new Owned(fields[0].replace('\\', '/'), root.relativize(source).toString().replace('\\', '/'),
                    authored, java, mapping, lineStarts(java), lineStarts(authored)));
        }
        return List.copyOf(result);
    }

    private static SourceMap parseMap(String[] lines, int sourceLength, int javaLength) throws IOException {
        if (!lines[1].equals("jx-map-v1\t" + sourceLength)) throw new IOException("JX source-map length/version mismatch");
        var segments = new ArrayList<SourceMap.Segment>();
        int end = 0;
        for (int index = 2; index < lines.length; index++) {
            String[] values = lines[index].split("\t", -1);
            if (values.length != 4 || !(values[3].equals("true") || values[3].equals("false")))
                throw new IOException("Malformed JX source-map segment");
            int start = number(values[0]), length = number(values[1]), original = number(values[2]);
            boolean linear = values[3].equals("true");
            if (start != end || length <= 0 || (long) start + length > javaLength || original > sourceLength
                    || linear && (long) original + length > sourceLength || segments.size() >= MAX_SEGMENTS)
                throw new IOException("Invalid/bounded JX source-map segment range");
            segments.add(new SourceMap.Segment(start, length, original, linear));
            end = start + length;
        }
        if (end != javaLength) throw new IOException("JX source map does not cover its generated Java snapshot");
        return new SourceMap(segments, sourceLength);
    }

    static String rewrite(String mappings, Owned[] sources, int nameCount) throws IOException {
        StringBuilder output = new StringBuilder(mappings.length());
        int source = 0, line = 0, column = 0, name = 0, outLine = 0, outColumn = 0, generatedColumn = 0;
        int position = 0, count = 0;
        while (position < mappings.length()) {
            char next = mappings.charAt(position);
            if (next == ';' || next == ',') {
                output.append(next); position++;
                if (next == ';') generatedColumn = 0;
                continue;
            }
            if (++count > MAX_SEGMENTS) throw new IOException("Browser source map exceeds segment bound");
            int[] values = new int[5]; int fields = 0;
            while (position < mappings.length() && mappings.charAt(position) != ';' && mappings.charAt(position) != ',') {
                if (fields == 5) throw new IOException("Too many source-map segment fields");
                long value = 0; int shift = 0, digit;
                do {
                    if (position >= mappings.length() || shift > 30 || (digit = BASE64.indexOf(mappings.charAt(position++))) < 0)
                        throw new IOException("Invalid source-map VLQ");
                    value |= (long) (digit & 31) << shift; shift += 5;
                } while ((digit & 32) != 0);
                long signed = (value & 1) == 0 ? value >>> 1 : -(value >>> 1);
                if (signed < Integer.MIN_VALUE || signed > Integer.MAX_VALUE) throw new IOException("Source-map VLQ overflow");
                values[fields++] = (int) signed;
            }
            if (fields != 1 && fields != 4 && fields != 5) throw new IOException("Invalid source-map segment arity");
            generatedColumn = plus(generatedColumn, values[0]);
            if (values[0] < 0 || generatedColumn < 0) throw new IOException("Non-monotonic source-map generated column");
            vlq(output, values[0]);
            if (fields == 1) continue;
            source = plus(source, values[1]); line = plus(line, values[2]); column = plus(column, values[3]);
            if (source < 0 || source >= sources.length || line < 0 || column < 0) throw new IOException("Invalid source-map original position");
            int targetLine = line, targetColumn = column;
            Owned owned = sources[source];
            if (owned != null) {
                if (line >= owned.javaLines().length) throw new IOException("Java source-map line exceeds its snapshot");
                long offset = (long) owned.javaLines()[line] + column;
                int end = line + 1 == owned.javaLines().length ? owned.java().length() : owned.javaLines()[line + 1];
                if (offset >= end) throw new IOException("Java source-map column exceeds its snapshot");
                int authored = owned.map().sourceOffset(offset);
                int found = java.util.Arrays.binarySearch(owned.sourceLines(), authored);
                targetLine = found >= 0 ? found : -found - 2;
                targetColumn = authored - owned.sourceLines()[targetLine];
            }
            vlq(output, values[1]); vlq(output, targetLine - outLine); vlq(output, targetColumn - outColumn);
            outLine = targetLine; outColumn = targetColumn;
            if (fields == 5) {
                name = plus(name, values[4]);
                if (name < 0 || name >= nameCount) throw new IOException("Invalid source-map name index");
                vlq(output, values[4]);
            }
            if (output.length() > MAX_MAP) throw new IOException("Composed mappings exceed size bound");
        }
        return output.toString();
    }

    private static int plus(int first, int second) throws IOException {
        try { return Math.addExact(first, second); }
        catch (ArithmeticException failure) { throw new IOException("Source-map position overflow", failure); }
    }

    private static void vlq(StringBuilder target, int number) {
        long value = number < 0 ? (-(long) number << 1) | 1 : (long) number << 1;
        do { int digit = (int) (value & 31); value >>>= 5; target.append(BASE64.charAt(value == 0 ? digit : digit | 32)); }
        while (value != 0);
    }

    private static int number(String value) throws IOException {
        try { int result = Integer.parseInt(value); if (result < 0) throw new NumberFormatException(); return result; }
        catch (NumberFormatException failure) { throw new IOException("Invalid JX source-map integer", failure); }
    }

    private static int[] lineStarts(String value) {
        return java.util.stream.IntStream.concat(java.util.stream.IntStream.of(0),
                java.util.stream.IntStream.range(0, value.length()).filter(index -> value.charAt(index) == '\n').map(index -> index + 1)).toArray();
    }

    private static String read(Path path, int maxBytes) throws IOException {
        if (Files.size(path) > maxBytes) throw new IOException("Debug/source-map input exceeds its byte bound: " + path.getFileName());
        byte[] bytes;
        try (var input = Files.newInputStream(path)) { bytes = input.readNBytes(maxBytes + 1); }
        if (bytes.length > maxBytes) throw new IOException("Debug/source-map input grew beyond its byte bound: " + path.getFileName());
        return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
    }

    private static Path safe(Path root, Path relative) throws IOException {
        Path base = root.toAbsolutePath().normalize(), result = base.resolve(relative).normalize();
        if (!result.startsWith(base) || Files.isSymbolicLink(base)) throw new IOException("Unsafe debug metadata path");
        Path current = base;
        for (Path part : base.relativize(result)) { current = current.resolve(part); if (Files.isSymbolicLink(current)) throw new IOException("Debug metadata must not follow symlinks"); }
        return result;
    }

    private static JsonArray array(JsonObject object, String name) throws IOException {
        if (!object.has(name) || !object.get(name).isJsonArray()) throw new IOException("Missing source-map array: " + name);
        return object.getAsJsonArray(name);
    }

    private static String string(JsonElement value, String role) throws IOException {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IOException("Expected source-map string: " + role);
        return value.getAsString();
    }

    record Owned(String javaPath, String sourcePath, String source, String java, SourceMap map,
                 int[] javaLines, int[] sourceLines) {}
}
