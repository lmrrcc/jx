package jx.compiler.references;

import java.lang.classfile.Annotation;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.Signature;
import java.lang.reflect.AccessFlag;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/** Reads explicit CLASS-retained annotations and real generic field signatures.
 * It does not load classes, run static initialization or inspect application code.
 * Maximum class input is one MiB. Raw, wildcard and type-variable contracts fail. */
public final class ReferenceScanner {
    public static final int MAX_CLASS_BYTES = 1024 * 1024;
    private ReferenceScanner() {}
    public static List<ReferenceDescriptor> scan(byte[] bytes) {
        if (bytes.length > MAX_CLASS_BYTES) throw new IllegalArgumentException("Reference class exceeds one MiB");
        ClassModel model = ClassFile.of().parse(bytes);
        String owner = model.thisClass().asInternalName().replace('/', '.');
        String hash = hash(bytes);
        List<ReferenceDescriptor> result = new ArrayList<>();
        for (FieldModel field : model.fields()) {
            for (Annotation annotation : annotations(field)) if (annotation.className().stringValue().equals("Ljx/ClientReference;")) {
                requirePublic(model); requireField(field);
                boolean nativeProps = field.fieldType().equalsString("Ljx/NativeClientPropsContract;");
                var signature = signature(field, nativeProps ? "Ljx/NativeClientPropsContract;" : "Ljx/ClientPropsContract;", nativeProps ? 2 : 1);
                requireMembers(annotation, Set.of("module", "exportName", "id", "propsSchema"));
                result.add(new ReferenceDescriptor(nativeProps ? ReferenceDescriptor.Kind.CLIENT_NATIVE : ReferenceDescriptor.Kind.CLIENT_PROPS, text(annotation, "module"),
                        text(annotation, "exportName"), text(annotation, "id"), text(annotation, "propsSchema"), "", owner,
                        field.fieldName().stringValue(), signature, hash));
            }
            for (Annotation annotation : annotations(field)) if (annotation.className().stringValue().equals("Ljx/ServerReference;")) {
                requirePublic(model); requireField(field);
                String descriptor = field.fieldType().stringValue();
                ReferenceDescriptor.Kind kind = switch (descriptor) {
                    case "Ljx/ServerFunction$Contract;" -> ReferenceDescriptor.Kind.FUNCTION;
                    case "Ljx/ServerFormAction$Contract;" -> ReferenceDescriptor.Kind.FORM;
                    default -> throw new IllegalArgumentException("Server reference is not a typed contract: " + owner + "." + field.fieldName().stringValue());
                };
                var signature = signature(field, descriptor, kind == ReferenceDescriptor.Kind.FUNCTION ? 2 : 1);
                requireMembers(annotation, Set.of("module", "exportName", "id", "inputSchema", "outputSchema"));
                result.add(new ReferenceDescriptor(kind, text(annotation, "module"), text(annotation, "exportName"), text(annotation, "id"),
                        text(annotation, "inputSchema"), text(annotation, "outputSchema"), owner,
                        field.fieldName().stringValue(), signature, hash));
            }
        }
        for (Annotation annotation : annotations(model)) if (annotation.className().stringValue().equals("Ljx/ClientReference;")) {
            requirePublic(model);
            var fields = model.fields().stream().filter(field -> field.fieldName().equalsString("JX")).toList();
            if (fields.size() != 1) throw new IllegalArgumentException("Client reference requires one typed JX field: " + owner);
            var field = fields.getFirst(); requireField(field);
            var signature = signature(field, "Ljx/ComponentType;", 1);
            requireMembers(annotation, Set.of("module", "exportName", "id", "propsSchema"));
            result.add(new ReferenceDescriptor(ReferenceDescriptor.Kind.CLIENT, text(annotation, "module"), text(annotation, "exportName"), text(annotation, "id"),
                    text(annotation, "propsSchema"), "", owner, "JX", signature, hash));
        }
        return List.copyOf(result);
    }
    private static List<Annotation> annotations(java.lang.classfile.AttributedElement element) {
        return element.findAttribute(Attributes.runtimeInvisibleAnnotations()).map(value -> value.annotations()).orElse(List.of());
    }
    private static void requirePublic(ClassModel model) {
        if (!model.flags().has(AccessFlag.PUBLIC)) throw new IllegalArgumentException("Reference owner must be public");
    }
    private static void requireField(FieldModel field) {
        if (!field.flags().has(AccessFlag.PUBLIC) || !field.flags().has(AccessFlag.STATIC) || !field.flags().has(AccessFlag.FINAL))
            throw new IllegalArgumentException("Reference field must be public static final");
    }
    private static String signature(FieldModel field, String descriptor, int arity) {
        if (!field.fieldType().equalsString(descriptor)) throw new IllegalArgumentException("Reference field descriptor differs");
        var signature = field.findAttribute(Attributes.signature()).orElseThrow(() -> new IllegalArgumentException("Raw reference field is not supported"));
        if (!(signature.asTypeSignature() instanceof Signature.ClassTypeSig type) ||
                !type.classDesc().descriptorString().equals(descriptor) || type.typeArgs().size() != arity)
            throw new IllegalArgumentException("Reference generic signature differs from its descriptor");
        for (var argument : type.typeArgs()) concrete(argument);
        return signature.signature().stringValue();
    }
    private static void concrete(Signature.TypeArg argument) {
        if (!(argument instanceof Signature.TypeArg.Bounded bounded) ||
                bounded.wildcardIndicator() != Signature.TypeArg.Bounded.WildcardIndicator.NONE)
            throw new IllegalArgumentException("Reference type arguments must be concrete");
        concrete(bounded.boundType());
    }
    private static void concrete(Signature signature) {
        switch (signature) {
            case Signature.ClassTypeSig type -> {
                type.outerType().ifPresent(ReferenceScanner::concrete);
                for (var argument : type.typeArgs()) concrete(argument);
            }
            case Signature.ArrayTypeSig array -> concrete(array.componentSignature());
            case Signature.BaseTypeSig ignored -> {}
            default -> throw new IllegalArgumentException("Reference type variables are not supported");
        }
    }
    private static void requireMembers(Annotation annotation, Set<String> expected) {
        Set<String> names = new java.util.HashSet<>();
        for (var element : annotation.elements()) if (!names.add(element.name().stringValue()))
            throw new IllegalArgumentException("Duplicate reference annotation member");
        if (!names.equals(expected)) throw new IllegalArgumentException("Unsupported reference annotation shape");
    }
    private static String text(Annotation annotation, String name) {
        for (var element : annotation.elements()) if (element.name().equalsString(name)) {
            if (element.value() instanceof AnnotationValue.OfString string) return string.stringValue();
            throw new IllegalArgumentException("Reference annotation value must be a string");
        }
        throw new IllegalArgumentException("Missing reference annotation value: " + name);
    }
    public static String hash(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 unavailable", impossible); }
    }
}
