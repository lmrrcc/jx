package jx;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeDateSlotTest {
    private final NativeClientPropsContract.DateSlot<Instant> slot =
            new NativeClientPropsContract.DateSlot<>("date", value -> value);
    @Test void nativeDateRangeAndPrecisionAreExplicitWithoutRounding() {
        for (long value : new long[] {0,-1,8_640_000_000_000_000L,-8_640_000_000_000_000L})
            assertEquals(value,slot.encodeValue(slot.decodeValue(value)));
        for (long value : new long[] {8_640_000_000_000_001L,-8_640_000_000_000_001L,Long.MAX_VALUE,Long.MIN_VALUE}) {
            assertThrows(IllegalArgumentException.class,()->slot.decodeValue(value));
            assertThrows(IllegalArgumentException.class,()->slot.encodeValue(Instant.ofEpochMilli(value)));
        }
        assertThrows(IllegalArgumentException.class,()->slot.encodeValue(Instant.ofEpochSecond(0,1)));
        assertThrows(IllegalArgumentException.class,()->slot.encodeValue(Instant.ofEpochSecond(-1,999_999_999)));
        assertThrows(IllegalArgumentException.class,()->slot.encodeValue(Instant.MAX));
        assertThrows(IllegalArgumentException.class,()->slot.encodeValue(Instant.ofEpochSecond(Instant.MAX.getEpochSecond())));
        assertThrows(NullPointerException.class,()->slot.encodeValue(null));
    }
    @Test void dateMetadataCannotDeclareUnrelatedAuthorityOrPrecision() {
        assertEquals(new NativeClientPropsContract.Metadata("date",NativeClientPropsContract.Kind.DATE,
                "","","instant-ms.v1"),slot.metadata());
        assertThrows(IllegalArgumentException.class,()->new NativeClientPropsContract.Metadata("date",
                NativeClientPropsContract.Kind.DATE,"authority","","instant-ms.v1"));
        assertThrows(IllegalArgumentException.class,()->new NativeClientPropsContract.Metadata("date",
                NativeClientPropsContract.Kind.DATE,"","nanoseconds","instant-ms.v1"));
    }
    @Test void mutableDateHandlesHaveADistinctDeclaredLayout() {
        var handle = new NativeClientPropsContract.DateHandleSlot<DateValue>("date", value -> value);
        assertEquals(new NativeClientPropsContract.Metadata("date",NativeClientPropsContract.Kind.DATE_HANDLE,
                "","","native-date.v1"), handle.metadata());
        assertNotEquals(slot.metadata(),handle.metadata());
        assertThrows(IllegalArgumentException.class,()->new NativeClientPropsContract.Metadata("date",
                NativeClientPropsContract.Kind.DATE_HANDLE,"","","instant-ms.v1"));
        assertThrows(IllegalArgumentException.class,()->new NativeClientPropsContract.Metadata("date",
                NativeClientPropsContract.Kind.DATE_HANDLE,"authority","","native-date.v1"));
    }
}
