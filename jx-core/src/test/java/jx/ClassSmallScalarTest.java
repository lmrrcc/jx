package jx;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClassSmallScalarTest {
    @Test void smallScalarsValidateTheirJavaTypesWithoutNarrowingOrCoercion() {
        for (byte value : new byte[]{Byte.MIN_VALUE, 0, Byte.MAX_VALUE})
            assertEquals(value, ClassSchema.BYTE.decode(value));
        for (short value : new short[]{Short.MIN_VALUE, 0, Short.MAX_VALUE})
            assertEquals(value, ClassSchema.SHORT.decode(value));
        for (char value : new char[]{0, 'A', '\u0100', '\ud800', '\udfff', '\uffff'})
            assertEquals(value, ClassSchema.CHARACTER.decode(value));
        for (ClassSchema.ValueType<?> type : List.of(ClassSchema.BYTE, ClassSchema.SHORT, ClassSchema.CHARACTER)) {
            for (Object wrong : List.of(0, 128, -129, 32768, -32769, 1.5, "A", "", "ab", true))
                assertThrows(IllegalArgumentException.class, () -> type.decode(wrong));
            assertThrows(IllegalArgumentException.class, () -> type.decode(null));
            assertNull(type.nullable().decode(null));
        }
        assertThrows(IllegalArgumentException.class, () -> ClassSchema.BYTE.decode((short) 1));
        assertThrows(IllegalArgumentException.class, () -> ClassSchema.SHORT.decode((byte) 1));
        assertThrows(IllegalArgumentException.class, () -> ClassSchema.CHARACTER.decode((short) 65));
    }

    record Small(byte tiny, short small, char letter, Character optional) {}
    @Test void recordAndPatchContractsPreservePrimitivesAndNullableCharacters() {
        var tiny = ClassSchema.field("tiny", ClassSchema.BYTE, Small::tiny);
        var small = ClassSchema.field("small", ClassSchema.SHORT, Small::small);
        var letter = ClassSchema.field("letter", ClassSchema.CHARACTER, Small::letter);
        var optional = ClassSchema.field("optional", ClassSchema.CHARACTER.nullable(), Small::optional);
        var schema = new ClassSchema<Small>(List.of(tiny, small, letter, optional), reader ->
                new Small(reader.get(tiny), reader.get(small), reader.get(letter), reader.get(optional)));
        Small value = new Small(Byte.MIN_VALUE, Short.MAX_VALUE, '\ud800', null);
        assertEquals(value, schema.read(field -> {
            if (field == tiny) return value.tiny();
            if (field == small) return value.small();
            if (field == letter) return value.letter();
            if (field == optional) return value.optional();
            throw new AssertionError("Unknown field");
        }));
        var patch = schema.patch().set(tiny, Byte.MAX_VALUE).set(small, Short.MIN_VALUE)
                .set(letter, '\uffff').set(optional, null);
        assertEquals(List.of(Byte.MAX_VALUE, Short.MIN_VALUE, '\uffff'),
                patch.entries().subList(0, 3).stream().map(StatePatch.Entry::value).toList());
        assertNull(patch.entries().getLast().value());
        assertThrows(IllegalArgumentException.class, () -> schema.patch().set(letter, null));
    }
}
