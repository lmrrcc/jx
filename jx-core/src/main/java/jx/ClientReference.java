package jx;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Versioned build declaration for a public Java/JX functional component's native
 * client export. The class must expose its typed public static final JX descriptor.
 * This describes the explicit props transport schema; it does not generate a
 * codec or authorize arbitrary native values. The producer JAR retains the
 * declaration and the consuming build chooses browser/SSR bridge files. */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface ClientReference {
    String id();
    String module();
    String exportName();
    String propsSchema();
}
