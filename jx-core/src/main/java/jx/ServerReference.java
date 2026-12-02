package jx;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Build metadata for a public static final {@link ServerFunction.Contract} or
 * {@link ServerFormAction.Contract} field with concrete generic arguments.
 * The Maven references goal reads class files without initializing the class.
 * Use shared constants for the annotation and actual contract/codec identifiers;
 * the generated host must verify the exported runtime contract before admission.
 * An annotation grants no authority and never selects a handler reflectively.
 * Logical modules are mapped to owned bridge files by the consuming build. */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.FIELD)
public @interface ServerReference {
    String id();
    String module();
    String exportName();
    String inputSchema();
    /** For a form action both schema members identify the same state codec. */
    String outputSchema();
}
