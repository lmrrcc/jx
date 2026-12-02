package jx.development;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static jx.development.PreviewProtocol.*;
import static org.junit.jupiter.api.Assertions.*;

class PreviewGatewayTest {
    @TempDir Path root;
    @Test void explicitAsyncAdapterKeepsCredentialsPrivateAndReleasesSavedInputs() throws Exception {
        try (var session = new PreviewSession(root); var adapter = new PreviewGateway()) {
            session.phase(Phase.READY);
            String uri = root.toUri().toString();
            var before = adapter.request(new PreviewGateway.Request(uri, Action.STATUS, List.of()));
            assertThrows(ExecutionException.class, () -> before.get(5, TimeUnit.SECONDS));
            var claim = adapter.request(new PreviewGateway.Request(uri, Action.CLAIM, List.of())).get(5, TimeUnit.SECONDS);
            assertEquals(0, claim.acceptedRevision());
            var submitted = adapter.request(new PreviewGateway.Request(uri, Action.REPLACE,
                    List.of(new Buffer("src/main/jx/App.jx", 4_000_000_000L, "unsaved")))).get(5, TimeUnit.SECONDS);
            assertEquals(1, submitted.acceptedRevision());
            assertEquals(4_000_000_000L, session.snapshot().buffers().getFirst().version());
            session.completed(session.snapshot(), "a".repeat(64), true, List.of(), "");
            var complete = adapter.request(new PreviewGateway.Request(uri, Action.STATUS, List.of())).get(5, TimeUnit.SECONDS);
            assertEquals(1, complete.completedRevision()); assertEquals(Phase.READY, complete.phase());
            String json = new com.google.gson.Gson().toJson(complete);
            assertFalse(json.contains("owner")); assertFalse(json.contains("token"));
            adapter.request(new PreviewGateway.Request(uri, Action.RELEASE, List.of())).get(5, TimeUnit.SECONDS);
            assertTrue(session.snapshot().buffers().isEmpty());
            adapter.close();
            assertThrows(ExecutionException.class, () -> adapter.request(new PreviewGateway.Request(uri, Action.CLAIM, List.of()))
                    .get(5, TimeUnit.SECONDS));
        }
    }
}
