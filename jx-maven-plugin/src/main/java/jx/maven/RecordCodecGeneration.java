package jx.maven;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import jx.compiler.RecordCodecGenerator;

/** Framework record generation, shared by Maven and the persistent worker. */
final class RecordCodecGeneration {
    record Result(int written, int removed) {}

    Result generate(List<String> types, List<Path> classPath, Path output, Path metadata, Path classes) throws IOException {
        var result = new ContractSourceOutput().write(ContractSourceOutput.Profile.RECORDS,
                new RecordCodecGenerator().generate(types, classPath), output, metadata, classes);
        return new Result(result.written(), result.removed());
    }
}
