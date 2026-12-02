package jx.spi;

import jx.View;

/** Optional renderer hook for preserving the native provenance of a view description.
 * Register a public no-argument implementation with {@link java.util.ServiceLoader}.
 * Core has no renderer dependency and constructs ordinary views when none is supported.
 *
 * <p>Providers are discovered once per core class loader, on first notification. At most
 * one may return true from {@link #supports()}. Construction and supports checks must be
 * bounded, nonblocking and must not construct views or invoke the notification API.
 * Notifications run synchronously on the constructing thread, after validation and final
 * field assignment. A provider must not construct views recursively, invoke components,
 * attach refs or perform external effects. It owns any renderer metadata and its lifetime;
 * core retains only the selected provider, never the notified views. Concurrent callers
 * may notify the same provider: synchronization or explicit thread restrictions belong
 * to the provider, not to an inferred request or component identity.
 *
 * <p>Provider failures propagate to the caller. There is no fallback that would silently
 * lose provenance. Discovery failures remain failures for this core class loader.
 */
public interface ViewConstructionRuntime {
    /** Whether this provider supports the current runtime. Called once during discovery;
     * an unsupported provider must not initialize its renderer as a side effect. */
    boolean supports();

    /** Receives a fully initialized, validated description. This is construction, not a
     * render or commit notification, and gives no mounted-state ownership. */
    void created(View view);

    /** Receives a description with a compiler construction site. The site is non-null
     * and belongs only to this construction, not its pre-evaluated children. Legacy
     * providers retain their existing behavior through the default delegation. */
    default void created(View view, SourceSite site) { created(view); }

    /** Replaces construction metadata with the original element's copy provenance.
     * Called after {@code created(copy)}. Both arguments are non-null, with the copy first.
     * {@code refReplaced} means an explicit native ref override was supplied, including
     * the same ref or null; it does not mean the ref value necessarily changed. Functional
     * refs carried inside a typed Java props value are not native ref overrides here.
     * Implementations must not invoke a ref or component during this notification. */
    void copied(View copy, View original, boolean refReplaced);
}
