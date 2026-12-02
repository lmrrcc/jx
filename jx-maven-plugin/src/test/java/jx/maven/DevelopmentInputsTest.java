package jx.maven;

import java.nio.file.*;
import java.util.List;
import jx.development.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DevelopmentInputsTest {
    @TempDir Path temporary;
    @Test void immutableJavaJxAndCssSnapshotUsesOverlaysAndCleansOnlyPrivateAssets() throws Exception {
        Path module = temporary.toRealPath(), java = module.resolve("src/main/java/Helper.java"),
                jx = module.resolve("src/main/jx/App.jx"), web = module.resolve("src/main/web");
        Files.createDirectories(java.getParent()); Files.createDirectories(jx.getParent()); Files.createDirectories(web);
        Files.writeString(java, "saved Java"); Files.writeString(jx, "saved JX");
        Files.writeString(web.resolve("app.css"), "saved CSS");
        try (var service = new PreviewSession(module); var client = new PreviewClient(module)) {
            service.phase(PreviewProtocol.Phase.READY); client.claim();
            client.replace(List.of(new PreviewProtocol.Buffer("src/main/java/Helper.java", 1, "unsaved Java"),
                    new PreviewProtocol.Buffer("src/main/jx/App.jx", 1, "unsaved JX"),
                    new PreviewProtocol.Buffer("src/main/web/app.css", 1, "unsaved CSS")));
            var captured = DevelopmentInputs.read(module, List.of(module.resolve("src")), service);
            assertEquals(DevelopmentInputs.observe(module, List.of(module.resolve("src")), service.snapshot()), captured.snapshot());
            Files.writeString(java, "later Java");
            assertEquals("unsaved Java", captured.java().getFirst().content());
            assertEquals("unsaved JX", captured.jx().getFirst().content());
            assertEquals(captured.java(), DevelopmentInputs.sources(module, captured.wire(module).java(), "src/main/java/", ".java"));
            Path owned;
            try (var assets = captured.web(web, module.resolve("target/jx"))) {
                owned = assets.owned(); assertEquals("unsaved CSS", Files.readString(assets.path().resolve("app.css")));
                assertEquals("saved CSS", Files.readString(web.resolve("app.css")));
            }
            assertFalse(Files.exists(owned)); assertEquals("saved JX", Files.readString(jx));
            client.release();
            assertEquals("later Java", DevelopmentInputs.read(module, List.of(module.resolve("src")), service).java().getFirst().content());
        }
    }
}
