package jx.http;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a portable operation interface for JX's {@code http-apis} generator.
 * The initial profile accepts public top-level interfaces without inheritance or
 * type parameters. Every operation takes one public record and returns one public
 * record, using required String, boolean and int fields. No application classes
 * are loaded by generation. Unsupported declarations fail with diagnostics.
 *
 * <p>The interface is the synchronous server port. The generated browser client
 * exposes cold cancellable tasks instead; cancellation suppresses completion but
 * cannot undo a server operation. Schema changes require coordinated regeneration.
 * Authentication and authorization remain the host application's responsibility.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface HttpApi {}
