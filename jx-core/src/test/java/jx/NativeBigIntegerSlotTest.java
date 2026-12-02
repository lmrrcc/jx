package jx;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeBigIntegerSlotTest {
    @Test void exactValuesUseSymmetricMagnitudeBoundsWithoutNumberConversion() {
        for (int bits : new int[] {1,8,54,64,4096}) {
            var slot = new NativeClientPropsContract.BigIntegerSlot<BigInteger>("integer",bits,value -> value);
            BigInteger bound = BigInteger.ONE.shiftLeft(bits);
            for (BigInteger value : new BigInteger[] {BigInteger.ZERO,BigInteger.ONE,BigInteger.ONE.negate(),
                    bound.subtract(BigInteger.ONE),bound.negate().add(BigInteger.ONE)})
                assertEquals(value,slot.decodeValue(slot.encodeValue(value)));
            assertThrows(IllegalArgumentException.class,()->slot.encodeValue(bound));
            assertThrows(IllegalArgumentException.class,()->slot.encodeValue(bound.negate()));
            assertThrows(IllegalArgumentException.class,()->slot.decodeValue(bound.toString()));
            assertThrows(IllegalArgumentException.class,()->slot.decodeValue(bound.negate().toString()));
        }
        var slot = new NativeClientPropsContract.BigIntegerSlot<BigInteger>("integer",64,value -> value);
        for (long value : new long[] {Long.MIN_VALUE,Long.MAX_VALUE,-9_007_199_254_740_993L,9_007_199_254_740_993L})
            assertEquals(BigInteger.valueOf(value),slot.decodeValue(slot.encodeValue(BigInteger.valueOf(value))));
    }
    @Test void malformedAndOversizedDecimalsCannotBypassTheDeclaredNativeLayout() {
        var slot = new NativeClientPropsContract.BigIntegerSlot<BigInteger>("integer",64,value -> value);
        for (String decimal : new String[] {"","-0","00","+1"," 1","1 ","1.0","1e3","1n","9".repeat(4097)})
            assertThrows(IllegalArgumentException.class,()->slot.decodeValue(decimal));
        assertThrows(NullPointerException.class,()->slot.encodeValue(null));
        assertThrows(NullPointerException.class,()->slot.decodeValue(null));
        for (int bits : new int[] {0,-1,4097,Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class,()->new NativeClientPropsContract.BigIntegerSlot<>("integer",bits,value -> BigInteger.ZERO));
        assertEquals(new NativeClientPropsContract.Metadata("integer",NativeClientPropsContract.Kind.BIG_INTEGER,
                "","64","bigint.v1"),slot.metadata());
        for (String limit : new String[] {"0","064","4097","-1","unknown"})
            assertThrows(IllegalArgumentException.class,()->new NativeClientPropsContract.Metadata("integer",
                    NativeClientPropsContract.Kind.BIG_INTEGER,"",limit,"bigint.v1"));
    }
}
