package jx;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.time.Instant;
import java.math.BigInteger;

/** Shared client props with a bounded data codec and separately declared native Flight slots.
 * The data codec serializes only D. It never serializes a View, function, form or promise handle.
 * The schema version covers both data and the ordered slot layout. Declare this immutable
 * contract once in the shared JAR; callbacks must be pure and must not capture request state.
 * Native values are borrowed from the current React/TeaVM generation, never checkpoints.
 */
public final class NativeClientPropsContract<P,D> {
    /** A declared native field. Slot identity belongs to its enclosing contract. */
    public sealed interface Slot<P> permits Child, FunctionSlot, FormSlot, PromiseSlot, FileSlot, DateSlot, DateHandleSlot, BigIntegerSlot, BinarySlot {
        String name();
        Metadata metadata();
    }
    /** One renderable View, including null, fragments and collections. Its native React tree
     * crosses Flight; arbitrary Java fields and callbacks inside it do not. Received native
     * objects are borrowed opaque nodes: React resolves deferred nodes and rejects invalid
     * objects at their rendered position, inside the application's boundaries. They are not
     * necessarily valid elements and are not inspected or resolved by the data codec. */
    public record Child<P>(String name, Function<P,View> value) implements Slot<P> {
        public Child { name = slotName(name); Objects.requireNonNull(value); }
        @Override public Metadata metadata() { return new Metadata(name, Kind.CHILD, "", "", ""); }
    }
    /** A handle to a declared typed server function, not an arbitrary local callback. */
    public record FunctionSlot<P,I,O>(String name, ServerFunction.Contract<I,O> contract,
            Function<P,ServerFunction<I,O>> value) implements Slot<P> {
        public FunctionSlot { name = slotName(name); Objects.requireNonNull(contract); Objects.requireNonNull(value); }
        @Override public Metadata metadata() {
            return new Metadata(name, Kind.FUNCTION, contract.id(), contract.input().schema(), contract.output().schema());
        }
    }
    /** A native server action whose original React metadata must survive useActionState. */
    public record FormSlot<P,S>(String name, ServerFormAction.Contract<S> contract,
            Function<P,ServerFormAction<S>> value) implements Slot<P> {
        public FormSlot { name = slotName(name); Objects.requireNonNull(contract); Objects.requireNonNull(value); }
        @Override public Metadata metadata() {
            return new Metadata(name, Kind.FORM, contract.id(), contract.state().schema(), contract.state().schema());
        }
    }
    /** A stable Java promise whose result crosses Flight through an explicit pure codec.
     * The promise itself is non-null; a resolved null requires codec-defined representation.
     * Encoding never waits for settlement. The receiving promise is stable for the exact
     * slot/native-promise identity pair within its TeaVM generation, as Hooks.use requires.
     * Results use a non-null string of at most 65,536 UTF-16 code units. The React adapter
     * accepts native Flight promises with a data-method then property, not arbitrary
     * accessor-based thenables. Rejection and codec failures reach React's normal boundary.
     * This does not cancel the producing operation or make the handle a checkpoint value. */
    public static final class PromiseSlot<P,T> implements Slot<P> {
        private final String name, resultSchema;
        private final WireCodec<T> codec;
        private final Function<P,Promise<T>> value;
        public PromiseSlot(String name, WireCodec<T> codec, Function<P,Promise<T>> value) {
            this.name = slotName(name); this.codec = ServerContracts.codec(codec);
            this.resultSchema = codec.schema(); this.value = Objects.requireNonNull(value);
        }
        @Override public String name() { return name; }
        public Function<P,Promise<T>> value() { return value; }
        @Override public Metadata metadata() {
            if (!resultSchema.equals(codec.schema())) throw new IllegalStateException("Native promise result schema changed");
            return new Metadata(name, Kind.PROMISE, "", "", resultSchema);
        }
        /** Called at settlement; the encoded string is non-null and bounded before transport. */
        public String encodeValue(T value) { metadata(); return bounded(codec.encode(value)); }
        /** Bounds and immutable schema are checked before the result decoder executes. */
        public T decodeValue(String payload) { metadata(); return codec.decode(bounded(payload)); }
    }
    /** One non-null native File with explicit metadata and a declared byte ceiling.
     * Native Flight carries its bytes as Blob; this slot additionally preserves filename
     * and lastModified. Names are untrusted text (at most 1024 UTF-16 units), MIME types
     * at most 256 units, and timestamps exact safe integers. The receiving check is after
     * Flight Blob allocation, not a wire-memory limit. Handles are generation-owned. */
    public record FileSlot<P>(String name, int maxBytes, Function<P,FormData.File> value) implements Slot<P> {
        public FileSlot { name = slotName(name); fileLimit(maxBytes); Objects.requireNonNull(value); }
        @Override public Metadata metadata() { return new Metadata(name, Kind.FILE, "", Integer.toString(maxBytes), "native-file.v1"); }
    }
    /** An immutable Java instant carried as a native Date. Only exact milliseconds
     * within the native Date range are admitted; sub-millisecond precision is never
     * silently discarded. A repeated native payload retains its Java identity, and
     * mutating that native Date after adaptation is rejected. */
    public record DateSlot<P>(String name, Function<P,Instant> value) implements Slot<P> {
        private static final long LIMIT = 8_640_000_000_000_000L;
        public DateSlot { name = slotName(name); Objects.requireNonNull(value); }
        @Override public Metadata metadata() { return new Metadata(name, Kind.DATE, "", "", "instant-ms.v1"); }
        public long encodeValue(Instant instant) {
            instant = Objects.requireNonNull(instant, "Native Date instant");
            if (instant.getNano() % 1_000_000 != 0)
                throw new IllegalArgumentException("Native Date requires exact millisecond precision");
            final long millis;
            try { millis = instant.toEpochMilli(); }
            catch (ArithmeticException overflow) { throw new IllegalArgumentException("Instant exceeds native Date range", overflow); }
            dateRange(millis);
            return millis;
        }
        public Instant decodeValue(long milliseconds) { dateRange(milliseconds); return Instant.ofEpochMilli(milliseconds); }
        private static void dateRange(long milliseconds) {
            if (milliseconds < -LIMIT || milliseconds > LIMIT)
                throw new IllegalArgumentException("Instant exceeds native Date range");
        }
    }
    /** A generation-owned native Date identity, including native Invalid Date. The
     * renderer requires a framework-bound DateValue; custom implementations do not
     * grant a native binding. Native mutation is visible through the handle. The
     * declared wire envelope contains one date field; native Flight's null encoding
     * represents Invalid Date explicitly. Identity follows the received native Date
     * or invalid envelope, never an inferred alias across Flight requests. */
    public record DateHandleSlot<P>(String name, Function<P,DateValue> value) implements Slot<P> {
        public DateHandleSlot { name = slotName(name); Objects.requireNonNull(value); }
        @Override public Metadata metadata() { return new Metadata(name, Kind.DATE_HANDLE, "", "", "native-date.v1"); }
    }
    /** Exact non-null integer carried by native Flight BigInt, never JavaScript Number.
     * maxBits is the magnitude bit length (1..4096), so both signs admit values up to
     * 2^maxBits-1 and zero is valid. The receiving limit follows native Flight parsing;
     * it does not replace the host's transport/allocation budget. BigInteger is an
     * immutable value; no object identity or cross-request alias is promised. */
    public record BigIntegerSlot<P>(String name, int maxBits, Function<P,BigInteger> value) implements Slot<P> {
        public BigIntegerSlot { name = slotName(name); integerLimit(maxBits); Objects.requireNonNull(value); }
        @Override public Metadata metadata() { return new Metadata(name, Kind.BIG_INTEGER, "", Integer.toString(maxBits), "bigint.v1"); }
        public String encodeValue(BigInteger integer) {
            integer = Objects.requireNonNull(integer, "Native BigInt integer");
            if (integer.abs().bitLength() > maxBits) throw new IllegalArgumentException("Native BigInt exceeds magnitude bit limit");
            return integer.toString();
        }
        public BigInteger decodeValue(String decimal) {
            decimal = Objects.requireNonNull(decimal, "Native BigInt decimal");
            // ceil(maxBits*log10(2)), conservatively rounded up, plus a possible sign.
            int maximumCharacters = (maxBits * 30103 + 99999) / 100000 + 1;
            if (decimal.length() > maximumCharacters || !decimal.matches("0|-?[1-9][0-9]*"))
                throw new IllegalArgumentException("Invalid native BigInt decimal");
            BigInteger result = new BigInteger(decimal);
            encodeValue(result);
            return result;
        }
    }
    /** A non-null native binary span with an explicit kind and ceiling of 0..8 MiB. Only
     * framework-bound handles of the declared kind are accepted. The receiving
     * check follows native Flight allocation and does not bound transport memory.
     * Native object identity is retained; original backing-buffer relationships
     * are not reconstructed after transport. */
    public record BinarySlot<P>(String name, BinaryValue.Kind kind, int maxBytes,
            Function<P,BinaryValue> value) implements Slot<P> {
        public BinarySlot { name = slotName(name); Objects.requireNonNull(kind); fileLimit(maxBytes); Objects.requireNonNull(value); }
        @Override public Metadata metadata() {
            return new Metadata(name, Kind.BINARY, "", Integer.toString(maxBytes),kind.wireTag());
        }
    }
    public enum Kind { CHILD, FUNCTION, FORM, PROMISE, FILE, DATE, DATE_HANDLE, BIG_INTEGER, BINARY }
    /** Public transport shape; IDs/schema metadata grant no server authority. */
    public record Metadata(String name, Kind kind, String id, String input, String output) {
        public Metadata {
            name = slotName(name); Objects.requireNonNull(kind);
            Objects.requireNonNull(id); Objects.requireNonNull(input); Objects.requireNonNull(output);
            if (kind == Kind.CHILD) {
                if (!id.isEmpty() || !input.isEmpty() || !output.isEmpty()) throw new IllegalArgumentException("Child slot has function metadata");
            } else if (kind == Kind.PROMISE) {
                if (!id.isEmpty() || !input.isEmpty()) throw new IllegalArgumentException("Promise slot has function metadata");
                schema(output);
            } else if (kind == Kind.FILE) {
                if (!id.isEmpty() || !output.equals("native-file.v1") || !input.matches("0|[1-9][0-9]{0,6}"))
                    throw new IllegalArgumentException("Invalid native file slot metadata");
                fileLimit(Integer.parseInt(input));
            } else if (kind == Kind.DATE) {
                if (!id.isEmpty() || !input.isEmpty() || !output.equals("instant-ms.v1"))
                    throw new IllegalArgumentException("Invalid native Date slot metadata");
            } else if (kind == Kind.DATE_HANDLE) {
                if (!id.isEmpty() || !input.isEmpty() || !output.equals("native-date.v1"))
                    throw new IllegalArgumentException("Invalid native Date handle metadata");
            } else if (kind == Kind.BIG_INTEGER) {
                if (!id.isEmpty() || !output.equals("bigint.v1") || !input.matches("[1-9][0-9]{0,3}"))
                    throw new IllegalArgumentException("Invalid native BigInt metadata");
                integerLimit(Integer.parseInt(input));
            } else if (kind == Kind.BINARY) {
                boolean binaryKind=false;
                for(BinaryValue.Kind candidate:BinaryValue.Kind.values())if(candidate.wireTag().equals(output))binaryKind=true;
                if (!id.isEmpty() || !binaryKind ||
                        !input.matches("0|[1-9][0-9]{0,6}"))
                    throw new IllegalArgumentException("Invalid native binary metadata");
                fileLimit(Integer.parseInt(input));
            } else {
                ServerContracts.id(id); schema(input); schema(output);
                if (kind == Kind.FORM && !input.equals(output)) throw new IllegalArgumentException("Form slot schemas differ");
            }
        }
    }
    /** Reconstruction boundary. Only fields belonging to the contract may be read.
     * Handles belong to this generation and their native references remain unchanged.
     * Function/form wrapper identity between repeated reads or decodes is not promised;
     * read each field once into the immutable props record. The React promise adapter
     * preserves exact slot/native-promise identity. No call invokes a server handler. */
    public interface Reader<P> {
        View get(Child<P> field);
        <I,O> ServerFunction<I,O> get(FunctionSlot<P,I,O> field);
        <S> ServerFormAction<S> get(FormSlot<P,S> field);
        /** Custom transport readers written before promise slots fail explicitly. */
        default <T> Promise<T> get(PromiseSlot<P,T> field) { throw new UnsupportedOperationException("Reader does not support promise slots"); }
        /** Custom transport readers written before file slots fail explicitly. */
        default FormData.File get(FileSlot<P> field) { throw new UnsupportedOperationException("Reader does not support file slots"); }
        /** Custom transport readers fail explicitly until they implement native Date slots. */
        default Instant get(DateSlot<P> field) { throw new UnsupportedOperationException("Reader does not support Date slots"); }
        /** Custom transport readers fail explicitly until they implement Date handles. */
        default DateValue get(DateHandleSlot<P> field) { throw new UnsupportedOperationException("Reader does not support Date handles"); }
        /** Custom readers fail explicitly until they implement exact native BigInt values. */
        default BigInteger get(BigIntegerSlot<P> field) { throw new UnsupportedOperationException("Reader does not support BigInt slots"); }
        /** Custom readers fail explicitly until they implement native binary spans. */
        default BinaryValue get(BinarySlot<P> field) { throw new UnsupportedOperationException("Reader does not support binary slots"); }
    }
    private final String id, schema, dataSchema;
    private final WireCodec<D> data;
    private final Function<P,D> dataValue;
    private final List<Slot<P>> slots;
    private final List<Metadata> layout;
    private final BiFunction<D,Reader<P>,P> construct;

    /** Requires 1–32 uniquely named slots. Null P/D values are accepted only when the
     * projection, data codec and constructor explicitly support them. The layout is copied;
     * changing a codec schema later is rejected before encoding or decoding. */
    public NativeClientPropsContract(String id, String schema, WireCodec<D> data, Function<P,D> dataValue,
            List<Slot<P>> slots, BiFunction<D,Reader<P>,P> construct) {
        this.id = ServerContracts.id(id); this.schema = schema(schema);
        this.data = ServerContracts.codec(data); this.dataSchema = data.schema();
        this.dataValue = Objects.requireNonNull(dataValue); this.construct = Objects.requireNonNull(construct);
        this.slots = List.copyOf(slots);
        if (this.slots.isEmpty() || this.slots.size() > 32) throw new IllegalArgumentException("Native props require 1 to 32 slots");
        var names = new HashSet<String>();
        for (Slot<P> slot : this.slots) if (!names.add(slot.name())) throw new IllegalArgumentException("Duplicate native props slot: " + slot.name());
        this.layout = this.slots.stream().map(Slot::metadata).toList();
    }
    public String id() { return id; }
    public String schema() { return schema; }
    public String dataSchema() { return dataSchema; }
    public List<Slot<P>> slots() { return slots; }
    public List<Metadata> layout() { return layout; }
    /** Finds the exact schema-owned field; an equal-looking foreign field is rejected. */
    public int index(Slot<P> slot) {
        Objects.requireNonNull(slot);
        for (int i = 0; i < slots.size(); i++) if (slots.get(i) == slot) return i;
        throw new IllegalArgumentException("Native props slot belongs to another contract");
    }
    /** Checks immutable codec/layout declarations without running value projections. */
    public void validate() {
        if (!dataSchema.equals(data.schema())) throw new IllegalStateException("Native props data schema changed");
        for (int i = 0; i < slots.size(); i++)
            if (!layout.get(i).equals(slots.get(i).metadata())) throw new IllegalStateException("Native props slot schema changed");
    }
    /** Encodes only the data projection, with the existing 65,536 UTF-16 code-unit bound.
     * Projection/codec errors propagate unchanged. Native slot getters are not called. */
    public String encodeData(P value) { validate(); return bounded(data.encode(dataValue.apply(value))); }
    /** Called after the renderer has validated every native transport slot. The string bound
     * and schema stability are checked before the data decoder; field membership is checked
     * before delegating to the supplied typed reader. Errors propagate unchanged. */
    public P decode(String payload, Reader<P> source) {
        validate(); Objects.requireNonNull(source);
        D decoded = data.decode(bounded(payload));
        return construct.apply(decoded, new Reader<>() {
            @Override public View get(Child<P> field) { index(field); return source.get(field); }
            @Override public <I,O> ServerFunction<I,O> get(FunctionSlot<P,I,O> field) { index(field); return source.get(field); }
            @Override public <S> ServerFormAction<S> get(FormSlot<P,S> field) { index(field); return source.get(field); }
            @Override public <T> Promise<T> get(PromiseSlot<P,T> field) { index(field); return source.get(field); }
            @Override public FormData.File get(FileSlot<P> field) { index(field); return source.get(field); }
            @Override public Instant get(DateSlot<P> field) { index(field); return source.get(field); }
            @Override public DateValue get(DateHandleSlot<P> field) { index(field); return source.get(field); }
            @Override public BigInteger get(BigIntegerSlot<P> field) { index(field); return source.get(field); }
            @Override public BinaryValue get(BinarySlot<P> field) { index(field); return source.get(field); }
        });
    }
    private static String bounded(String value) {
        if (Objects.requireNonNull(value, "Native props data payload").length() > WireCodec.MAX_CHARACTERS)
            throw new IllegalArgumentException("Native props data exceeds 65536 UTF-16 code units");
        return value;
    }
    private static void fileLimit(int limit) {
        if (limit < 0 || limit > FormData.File.MAX_READ_BYTES)
            throw new IllegalArgumentException("Native file limit must be in 0.." + FormData.File.MAX_READ_BYTES);
    }
    private static void integerLimit(int bits) {
        if (bits < 1 || bits > 4096) throw new IllegalArgumentException("Native BigInt limit must be in 1..4096 bits");
    }
    private static String schema(String value) {
        if (Objects.requireNonNull(value).isBlank() || value.length() > 128) throw new IllegalArgumentException("Invalid native props schema");
        return value;
    }
    private static String slotName(String value) {
        if (!Objects.requireNonNull(value).matches("[a-zA-Z][a-zA-Z0-9_]{0,63}") ||
                value.equals("constructor") || value.equals("prototype")) throw new IllegalArgumentException("Invalid native props slot name");
        return value;
    }
}
