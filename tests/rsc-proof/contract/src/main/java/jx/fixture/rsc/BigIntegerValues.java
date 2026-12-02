package jx.fixture.rsc;

import java.math.BigInteger;

/** Exact Java fixture values shared by independently compiled sender probes. */
public final class BigIntegerValues {
    private BigIntegerValues() {}
    public static BigInteger value(String mode) {
        return switch (mode) {
            case "zero" -> BigInteger.ZERO;
            case "above53" -> new BigInteger("9007199254740993");
            case "longmin" -> BigInteger.valueOf(Long.MIN_VALUE);
            case "longmax" -> BigInteger.valueOf(Long.MAX_VALUE);
            case "max" -> BigInteger.ONE.shiftLeft(4096).subtract(BigInteger.ONE);
            case "min" -> BigInteger.ONE.shiftLeft(4096).negate().add(BigInteger.ONE);
            case "overflow" -> BigInteger.ONE.shiftLeft(4096);
            case "null" -> null;
            default -> throw new IllegalArgumentException("Unknown BigInt fixture mode");
        };
    }
}
