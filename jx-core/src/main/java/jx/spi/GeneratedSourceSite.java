package jx.spi;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Compiler metadata for a static final {@link SourceSite} field. The native backend
 * reads classfile metadata without loading application classes. Version 1 identifies
 * a field by its actual declaring binary class name and field name; source coordinates
 * come from its real bytecode initializer and the compiler's source map.
 * This annotation does not authorize access to a source path or a server resource. */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.FIELD)
public @interface GeneratedSourceSite {
    int version() default 1;
}
