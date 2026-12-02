package jx.http;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Declares one JSON POST operation in an {@link HttpApi}.
 * Paths are literal same-origin absolute paths, without templates, queries,
 * fragments, encoded segments or traversal. Required record component names are
 * the JSON field names. The generated transport carries a schema fingerprint,
 * rejects a mismatch before invoking the server operation, and never retries.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface Post {
    /** Literal HTTP path, for example {@code /api/greeting}. */
    String value();
}
