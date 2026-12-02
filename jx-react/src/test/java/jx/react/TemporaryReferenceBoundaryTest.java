package jx.react;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TemporaryReferenceBoundaryTest {
    @Test void invalidHeaderSchemasFailBeforeAnyNativeOwnerIsCreated() {
        for (String schema : new String[]{"", " callback.v1", "callback.v1 ", "a\r\nb", "é", "a".repeat(129)})
            assertThrows(IllegalArgumentException.class, () ->
                new ReactTemporaryReferences<String>(schema, 2, Duration.ofSeconds(1)));
        assertThrows(NullPointerException.class, () ->
            new ReactTemporaryReferences<String>(null, 2, Duration.ofSeconds(1)));
    }
    @Test void invalidLimitsFailBeforeAnyNativeOwnerIsCreated() {
        for (int capacity : new int[]{0,33,Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class, () ->
                new ReactTemporaryReferences<String>("callback.v1",capacity,Duration.ofSeconds(1)));
        for (Duration timeout : new Duration[]{Duration.ZERO,Duration.ofMillis(-1),Duration.ofMillis(10001)})
            assertThrows(IllegalArgumentException.class, () ->
                new ReactTemporaryReferences<String>("callback.v1",2,timeout));
    }
}
