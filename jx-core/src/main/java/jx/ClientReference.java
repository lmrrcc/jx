package jx;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Versioned build declaration for a public Java/JX functional component's native
 * client export. The class must expose its typed public static final JX descriptor.
 * This describes the explicit props transport schema; it does not generate a
 * codec or authorize arbitrary native values. The producer JAR retains the
 * declaration and the consuming build chooses browser/SSR bridge files.
 * On a field, the declaration instead requires a public static final
 * {@link ClientPropsContract} or {@link NativeClientPropsContract}; generated
 * consumers use the declared data codec/native-slot layout and validate its
 * ID/schema before binding or exporting a component. */
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE, ElementType.FIELD})
public @interface ClientReference {
    String id();
    String module();
    String exportName();
    String propsSchema();
}
