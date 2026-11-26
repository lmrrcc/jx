package jx.spi;

import java.util.Objects;
import java.util.ServiceLoader;
import jx.View;

/** Dispatches construction metadata to an optional renderer, without a renderer dependency.
 * Core view constructors notify this API themselves. A framework {@link View.Extension}
 * may call {@link #created(View)} once, after all its fields and invariants are established.
 * Copy factories call {@link #copied(View, View, boolean)} after constructing their result.
 * Neither notification means the description has rendered or committed.
 *
 * <p>Discovery uses the class loader owning {@link ViewConstructionRuntime}, through
 * {@link ServiceLoader#load(Class, ClassLoader)}, and examines at most 16 providers.
 * A caller's context class loader never selects or replaces the provider. Zero supported
 * providers is a no-op; multiple supported providers or a seventeenth provider fail
 * explicitly. The result, including a discovery failure, is retained for this core class
 * loader. Provider callbacks run outside the discovery lock. A per-thread guard rejects
 * recursive notifications and is always cleared after a callback, including a failure.
 * The guard does not identify sessions, fibers, components, or mounted owners.
 */
public final class ViewConstruction {
    private static final int MAX_PROVIDERS = 16;
    private static final Object DISCOVERY_LOCK = new Object();
    private static final ThreadLocal<Boolean> NOTIFYING = new ThreadLocal<>();
    private static volatile Resolution resolution;
    private static boolean discovering;

    private ViewConstruction() {}

    /** Notifies a fully initialized description. Null is rejected even without a provider.
     * Callback failures are propagated unchanged; recursive notification is rejected with
     * {@link IllegalStateException}. Providers must not publish a still-constructing view
     * to another thread from this callback. */
    public static void created(View view) {
        Objects.requireNonNull(view, "view");
        ViewConstructionRuntime runtime = runtime();
        if (runtime == null) return;
        enter();
        try { runtime.created(view); }
        finally { NOTIFYING.remove(); }
    }

    /** Notifies a copy after its construction notification. Arguments are copy first and
     * original second; null is rejected. An explicit native ref override, even null or the
     * same ref, sets {@code refReplaced}. Original and copy are otherwise not mutated. */
    public static void copied(View copy, View original, boolean refReplaced) {
        Objects.requireNonNull(copy, "copy");
        Objects.requireNonNull(original, "original");
        ViewConstructionRuntime runtime = runtime();
        if (runtime == null) return;
        enter();
        try { runtime.copied(copy, original, refReplaced); }
        finally { NOTIFYING.remove(); }
    }

    private static void enter() {
        if (Boolean.TRUE.equals(NOTIFYING.get()))
            throw new IllegalStateException("A view construction provider must not construct views or notify recursively");
        NOTIFYING.set(Boolean.TRUE);
    }

    private static ViewConstructionRuntime runtime() {
        Resolution known = resolution;
        if (known != null) return known.result();
        synchronized (DISCOVERY_LOCK) {
            known = resolution;
            if (known != null) return known.result();
            if (discovering)
                throw new IllegalStateException("A view construction provider must not construct views during discovery");
            discovering = true;
            try {
                ViewConstructionRuntime selected = null;
                int count = 0;
                var providers = ServiceLoader.load(ViewConstructionRuntime.class,
                        ViewConstructionRuntime.class.getClassLoader()).iterator();
                while (providers.hasNext()) {
                    if (++count > MAX_PROVIDERS)
                        throw new IllegalStateException("More than 16 view construction providers are registered");
                    ViewConstructionRuntime candidate = providers.next();
                    if (candidate.supports()) {
                        if (selected != null)
                            throw new IllegalStateException("Multiple view construction providers support this runtime");
                        selected = candidate;
                    }
                }
                known = new Resolution(selected, null, null);
            } catch (RuntimeException failure) {
                known = new Resolution(null, failure, null);
            } catch (Error failure) {
                known = new Resolution(null, null, failure);
            } finally {
                discovering = false;
            }
            resolution = known;
            return known.result();
        }
    }

    private record Resolution(ViewConstructionRuntime runtime, RuntimeException failure, Error error) {
        ViewConstructionRuntime result() {
            if (failure != null) throw failure;
            if (error != null) throw error;
            return runtime;
        }
    }
}
