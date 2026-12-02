package jx.react;

import jx.*;
import jx.spi.ViewConstruction;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.Consumer;
import org.teavm.jso.*;

/** React adapter for TeaVM-compiled Java. Client operations belong to the browser main thread;
 * server hosts enter through {@link ReactServerComponents} or {@link ReactServer}.
 * React owns invocation, hooks, scheduling, keys, and reconciliation; this class converts descriptions. */
public final class React {
    private static final JSObject COMPONENTS = weakMap();
    private static final JSObject CONTEXTS = weakMap();
    private static final JSObject REFS = weakMap();
    // The react-server condition omits client class components. Initialize this
    // adapter only when a client boundary is actually composed, not for every view.
    private static final class ErrorBoundaryType {
        private static final JSObject TYPE = boundaryType(NativeTree.MATERIALIZE, HotReload.enabled());
    }
    private React() {}
    /** The version exported by the loaded {@code react} runtime, not a JX build constant. */
    @JSBody(script = "return React.version;", imports = @JSBodyImport(alias = "React", fromModule = "react"))
    public static native String version();
    /** The version exported by the loaded {@code react-dom} runtime. */
    @JSBody(script = "return ReactDOM.version;", imports = @JSBodyImport(alias = "ReactDOM", fromModule = "react-dom"))
    public static native String domVersion();
    /** The version exported by the loaded {@code react-dom/client} runtime. */
    @JSBody(script = "return ReactDOMClient.version;", imports = @JSBodyImport(alias = "ReactDOMClient", fromModule = "react-dom/client"))
    public static native String clientVersion();

    /** Invokes React DOM's unstable legacy batching API and returns the callback's Java value,
     * including null, without changing its identity. Callback failures propagate to the caller.
     * Modern roots already batch automatically; this does not force a synchronous DOM commit.
     * Like the native export, this API may change with a future React version. */
    public static <T> T unstableBatchedUpdates(Supplier<T> action) {
        Objects.requireNonNull(action);
        return Interop.value(batchedNative(action::get));
    }
    @JSFunctor interface Batch extends JSObject { Object run(); }
    @JSBody(params = "action", script = "return ReactDOM.unstable_batchedUpdates(action);",
            imports = @JSBodyImport(alias = "ReactDOM", fromModule = "react-dom"))
    private static native Object batchedNative(Batch action);
    @JSFunctor interface Render extends JSObject { JSObject render(JSObject props); }
    @JSFunctor interface ScopedRender extends JSObject { JSObject render(JSObject props, JSObject root); }
    @JSFunctor interface Handler extends JSObject { void handle(JSObject event); }
    @JSFunctor interface FailureView extends JSObject { JSObject render(JSObject error, JSObject root); }
    @JSFunctor interface Detach extends JSObject { void run(); }
    @JSFunctor interface Attach extends JSObject { Detach attach(JSObject node); }
    @JSFunctor interface Compare extends JSObject { boolean same(Object previous, Object next); }
    static { Async.installRuntime(AsyncBridge.INSTANCE); }
    /** Framework wrappers keep Java children until their final reconciliation key is known. */
    @FunctionalInterface private interface Description { int build(NativeTree tree, String path); }
    private record NativeDescription(Description build) implements View.ElementExtension {
        private NativeDescription(Description build) {
            this.build = Objects.requireNonNull(build);
            ViewConstruction.created(this);
        }
    }
    private record NativeElement(JSObject element) implements View.ElementExtension {
        private NativeElement(JSObject element) {
            this.element = Objects.requireNonNull(element);
            ViewConstruction.created(this);
        }
        @Override public String key() { return nativeKey(element); }
    }
    private record NativePortal(View child, JSObject target, String path,
            NativeTree.PortalSlot slot) implements View.Extension {
        private NativePortal(View child, JSObject target, String path, NativeTree.PortalSlot slot) {
            this.child = Objects.requireNonNull(child);
            this.target = Objects.requireNonNull(target);
            this.path = Objects.requireNonNull(path);
            this.slot = Objects.requireNonNull(slot);
            ViewConstruction.created(this);
        }
    }
    /** Borrowed React node, including a deferred Flight child. It is not necessarily an element. */
    private record NativeChild(JSObject value) implements View.Extension {}
    /** Error boundary for descendant rendering/lifecycle errors, including Java exceptions.
     * Like React itself, this does not catch event callbacks or asynchronous work. */
    public static View boundary(View child, Function<Throwable, View> fallback) {
        Objects.requireNonNull(fallback);
        return new NativeDescription((tree, path) -> {
            String owner = HotReload.bindingOwner();
            return tree.element(ErrorBoundaryType.TYPE, boundaryProps((error, root) -> {
                Throwable javaError = JSExceptions.getJavaException(error);
                // A native class invokes this callback later. Enter only a conversion
                // scope; hooks/commits belong to the returned child components.
                JSObject frame = HotReload.begin(owner + "/" + path + "/fallback", "", false, root);
                try {
                    return ReactCreations.render(() -> fallback.apply(javaError == null
                            ? new IllegalStateException(errorMessage(error)) : javaError));
                } finally { HotReload.end(frame); }
            }), prepare(tree, child, path + "/content", path + "/content", null));
        });
    }
    /** One commit measured by {@link #profiler}: React's {@code onRender} arguments. {@code phase}
     * is {@code mount}, {@code update} or {@code nested-update}; times are milliseconds. */
    public record Profile(String id, String phase, double actualDuration, double baseDuration, double startTime, double commitTime) {}
    @JSFunctor interface OnRender extends JSObject { void render(String id, String phase, double actual, double base, double start, double commit); }
    /** React's {@code Profiler}: reports each commit of the children. The callback runs after
     * commit, outside rendering. Timings are zero in a production React build. */
    public static View profiler(String id, Consumer<Profile> onRender, Object... children) {
        Objects.requireNonNull(id); Objects.requireNonNull(onRender);
        View child = Views.fragment(children);
        return new NativeDescription((tree, path) -> tree.element(reactType("Profiler"),
                profilerProps(id, (name, phase, actual, base, start, commit) ->
                    onRender.accept(new Profile(name, phase, actual, base, start, commit))),
                prepare(tree, child, path + "/profiler", path + "/profiler", null)));
    }
    /** React's {@code StrictMode} around part of a tree: development checks, including repeated
     * effect setup and cleanup, apply to the children only. */
    public static View strictMode(Object... children) {
        View child = Views.fragment(children);
        return new NativeDescription((tree, path) -> tree.element(reactType("StrictMode"), null,
                prepare(tree, child, path + "/strict", path + "/strict", null)));
    }
    /** React's {@code Suspense}: shows {@code fallback} while a descendant is suspended, for
     * example in {@link Hooks#use(Promise)}, and the children once they can render. {@code fallback}
     * may be null to show nothing. */
    public static View suspense(View fallback, Object... children) {
        View child = Views.fragment(children);
        return new NativeDescription((tree, path) -> tree.suspense(reactType("Suspense"), null,
                prepare(tree, fallback, path + "/fallback", path + "/fallback", null),
                prepare(tree, child, path + "/content", path + "/content", null)));
    }
    /** The JX promise that settles like a JavaScript promise or thenable, for browser APIs such as
     * {@code fetch}. A rejection that is not a Java exception becomes an {@link IllegalStateException}
     * with the JavaScript message. */
    public static Promise<JSObject> promise(JSObject thenable) { return AsyncBridge.promise(Objects.requireNonNull(thenable)); }
    /** The JavaScript promise that settles like {@code promise}, for explicit interop. The same
     * object is returned for the same promise. */
    public static JSObject thenable(Promise<?> promise) { return AsyncBridge.thenable(Objects.requireNonNull(promise)); }

    /** Borrow a genuine native File for explicit framework/JavaScript interoperability.
     * Intrinsic File brand checks reject arbitrary objects and Blob-only values. The Java
     * handle remains stable for this File in the current TeaVM generation; retaining it
     * retains the native immutable data. Metadata is untrusted and grants no filesystem
     * authority. Reads use the bounded {@link FormData.File} API, not eager copying. */
    public static FormData.File file(JSObject file) { return BrowserFiles.borrow(file); }

    /** Creates a new native Date identity from an exact millisecond Instant. Null,
     * finer precision and instants outside the native Date range are rejected. */
    public static jx.DateValue date(java.time.Instant instant) { return BrowserDates.create(instant); }

    /** Adapts a genuine native Date without copying. Repeated adaptation retains
     * Java handle identity; native and Java aliases observe mutations. Invalid Date
     * is represented explicitly by DateValue.instant() returning Optional.empty(). */
    public static jx.DateValue date(JSObject date) { return BrowserDates.borrow(date); }

    /** Creates a new native Invalid Date identity, recoverable through setInstant. */
    public static jx.DateValue invalidDate() { return BrowserDates.invalid(); }

    /** Copies raw bytes immediately into a new native binary identity of the declared
     * kind. Null, contents above 8 MiB and typed-array lengths not divisible by
     * bytesPerElement fail before native allocation. Bytes are not numerically
     * converted; typed-array element interpretation uses the native platform order. */
    public static jx.BinaryValue binary(jx.BinaryValue.Kind kind, byte[] bytes) { return BrowserBinaries.create(kind, bytes); }

    /** Borrows a genuine native value of a declared BinaryValue.Kind without copying. The same
     * object retains handle identity; only its byte span is exposed. Detached buffers,
     * SharedArrayBuffer backing and spans above 8 MiB are rejected. */
    public static jx.BinaryValue binary(JSObject value) { return BrowserBinaries.borrow(value); }
    /** Create an immutable native File from Java bytes in a browser or a host with File support.
     * Copies all bytes synchronously before returning; later changes to {@code contents} and
     * arrays returned by {@link FormData.File#readBytes(int)} cannot alter the file. Contents
     * are limited to 8 MiB, name to 1024 UTF-16 units and type to 256. Null inputs fail.
     * Native File normalization applies: lone filename surrogates become replacement characters,
     * MIME ASCII letters become lowercase and non-printable/non-ASCII MIME types become empty.
     * The signed millisecond timestamp must be within ±(2^53−1), checked before conversion.
     * This creates bytes, not filesystem access, content validation or checkpoint data.
     * @throws IllegalArgumentException if a bound or exact timestamp requirement is violated
     * @throws NullPointerException if contents, name or type is null
     */
    public static FormData.File file(byte[] contents, String name, String type, long lastModified) {
        return BrowserFiles.create(contents, name, type, lastModified);
    }
    /** React's {@code Activity}: while {@code visible} is false the children are hidden in the DOM
     * and their effects are cleaned up, but their state and DOM are kept; showing them again runs
     * the effects again. */
    public static View activity(boolean visible, Object... children) {
        View child = Views.fragment(children);
        return new NativeDescription((tree, path) -> tree.element(reactType("Activity"),
                activityProps(visible ? "visible" : "hidden"),
                prepare(tree, child, path + "/activity", path + "/activity", null)));
    }
    /** Names and CSS classes of a {@link #viewTransition(ViewTransitionOptions, Object...)}; React's
     * {@code name}, {@code default}, {@code enter}, {@code exit}, {@code update} and {@code share}
     * props. A null component keeps React's default. */
    public record ViewTransitionOptions(String name, String defaultClass, String enter, String exit, String update, String share) {
        /** Only a name, to pair this boundary with another one in a shared element transition. */
        public static ViewTransitionOptions named(String name) { return new ViewTransitionOptions(Objects.requireNonNull(name), null, null, null, null, null); }
    }
    /** React's {@code ViewTransition}: when the children change inside a transition, the browser
     * animates between the old and the new picture. Browsers without view transitions apply the
     * update without animation. */
    public static View viewTransition(Object... children) { return viewTransition(new ViewTransitionOptions(null, null, null, null, null, null), children); }
    /** As {@link #viewTransition(Object...)}, with a name and literal animation classes.
     * This source-compatible convenience predates the full typed options overload. */
    public static View viewTransition(ViewTransitionOptions options, Object... children) {
        Objects.requireNonNull(options);
        View child = Views.fragment(children);
        return new NativeDescription((tree, path) -> {
            JSObject props = object();
            if (options.name() != null) set(props, "name", Interop.text(options.name()));
            if (options.defaultClass() != null) set(props, "default", Interop.text(options.defaultClass()));
            if (options.enter() != null) set(props, "enter", Interop.text(options.enter()));
            if (options.exit() != null) set(props, "exit", Interop.text(options.exit()));
            if (options.update() != null) set(props, "update", Interop.text(options.update()));
            if (options.share() != null) set(props, "share", Interop.text(options.share()));
            return tree.element(reactType("ViewTransition"), props,
                    prepare(tree, child, path + "/transition", path + "/transition", null));
        });
    }
    /** React's complete public ViewTransition options/callback surface. The separately
     * documented animation handles expose a time-based subset of Web Animations. */
    public static View viewTransition(ViewTransitions.Options options, Object... children) {
        Objects.requireNonNull(options);
        View child = Views.fragment(children);
        return new NativeDescription((tree, path) -> tree.element(reactType("ViewTransition"), ViewTransitionBridge.props(options),
                prepare(tree, child, path + "/transition", path + "/transition", null)));
    }
    /** React's {@code addTransitionType}: labels the running transition, so that CSS and view
     * transition classes can tell for example forward from backward navigation. Call it inside a
     * transition action. */
    public static void addTransitionType(String type) { addTransitionTypeNative(Objects.requireNonNull(type)); }
    /** React DOM's {@code requestFormReset}: resets the uncontrolled fields of a form to their
     * defaults when the running transition ends. Call it inside a transition, with the form taken
     * from an event, for example {@code event.currentTarget()} of a submit event. */
    public static void requestFormReset(EventTarget form) {
        if (!(form instanceof BrowserTarget target)) throw new IllegalArgumentException("requestFormReset needs a form element from a browser event");
        requestFormResetNative(target.element);
    }
    /** As {@link #requestFormReset(EventTarget)}, for a form held by a {@link DomRef}. */
    public static void requestFormReset(DomElement form) {
        if (!(form instanceof BrowserElement element)) throw new IllegalArgumentException("requestFormReset needs a form element from a DomRef");
        requestFormResetNative(element.element);
    }
    /** React's {@code createPortal}: renders the children into another DOM element while they stay
     * part of this React tree, so context and event bubbling follow the React parent. The target
     * comes from a {@link DomRef} or from {@link #documentBody()} and must stay in the document. */
    public static View portal(DomElement target, Object... children) {
        if (!(Objects.requireNonNull(target) instanceof BrowserElement browser))
            throw new IllegalArgumentException("A portal target must be a DOM element of this renderer");
        return new NativePortal(Views.fragment(children), browser.element, HotReload.viewPath(),
                new NativeTree.PortalSlot());
    }
    /** The document's body element, the usual target of a portal. */
    public static DomElement documentBody() { return new BrowserElement(body()); }
    /** React's {@code flushSync}: runs the updates in {@code action} and commits them to the DOM
     * before returning. Use it rarely; it forces a synchronous render and must not be called
     * during rendering or from an effect. */
    public static void flushSync(Runnable action) {
        Objects.requireNonNull(action);
        flushSyncNative(action::run);
    }
    /** React's standalone {@code startTransition}: runs {@code action} now and marks the state
     * updates it makes as a transition. It reports no pending state; use
     * {@link Hooks#useTransition()} for that. */
    public static void startTransition(Runnable action) {
        Objects.requireNonNull(action);
        startTransitionNative(action::run);
    }
    /** React's standalone {@code startTransition} with an asynchronous action, usually
     * {@code () -> Async.run(() -> ...)}: {@code action} runs now and the transition lasts until
     * the promise it returns is settled. Updates made after an {@code await} belong to a
     * transition only when they are wrapped in one again. */
    public static void startTransitionAsync(Supplier<? extends Promise<?>> action) {
        Objects.requireNonNull(action);
        startTransitionPromiseNative(() -> AsyncBridge.thenable(Objects.requireNonNull(action.get(), "The transition action returned null")));
    }
    /** Explicit event failure routing, because React error boundaries do not catch event handlers. */
    public static EventHandler guarded(EventHandler handler, Consumer<RuntimeException> failure) {
        Objects.requireNonNull(handler); Objects.requireNonNull(failure);
        return event -> { try { handler.handle(event); } catch (RuntimeException error) { failure.accept(error); } };
    }
    /** Typed external React binding. The binding owns deliberate conversion of its known props schema. */
    public static <P> ComponentType<P> binding(String name, JSObject nativeComponent, Function<P, JSObject> props) {
        Objects.requireNonNull(nativeComponent); Objects.requireNonNull(props);
        return new ComponentType<>(name, value -> new NativeElement(external(nativeComponent, Objects.requireNonNull(props.apply(value)))));
    }
    /** Export once for use in an ordinary React tree. The decoder validates the foreign props schema.
     * In development, a mounted export has a caller-owned React lifetime and no qualified JX hot
     * path. Checkpoint capture/replacement is refused until every such instance truly unmounts;
     * Activity hiding is not unmounting. Ordinary React hooks and production rendering are unchanged. */
    public static <P> JSObject exportComponent(ComponentType<P> component, Function<JSObject, P> decode) {
        Objects.requireNonNull(component); Objects.requireNonNull(decode);
        Hooks.installRuntime(ReactHooks.INSTANCE);
        Render render = props -> {
            HotReload.exportedOwner();
            return ReactCreations.render(() -> component.render(decode.apply(props)));
        };
        return nativeFunction(render, NativeTree.MATERIALIZE, component.name());
    }
    public static <P> Root mount(String elementId, ComponentType<P> component, P props) {
        return mount(elementId, component, props, false);
    }
    /** Enables React development checks, including repeated effect setup/cleanup. */
    public static <P> Root mountStrict(String elementId, ComponentType<P> component, P props) {
        return mount(elementId, component, props, true);
    }
    /** An error reported to a root callback. {@code error} is the Java exception that was thrown,
     * or an {@link IllegalStateException} with the JavaScript message; for a recoverable error its
     * {@linkplain Throwable#getCause() cause} is the error React recovered from, when known.
     * {@code componentStack} names the components around the failure and may be empty. */
    public record RootError(Throwable error, String componentStack) {}
    /** React's {@code createRoot} options. A null component keeps React's default.
     * {@code onCaughtError} reports errors an error boundary caught, {@code onUncaughtError}
     * errors no boundary caught (React then removes the tree; supplying this replaces React's
     * default report to the browser), {@code onRecoverableError} errors React recovered from by
     * rendering again. The callbacks run outside rendering. {@code identifierPrefix} is put in
     * front of every {@link Hooks#useId()} of the root, to keep several roots on one page apart. */
    public record RootOptions(String identifierPrefix, Consumer<RootError> onCaughtError, Consumer<RootError> onUncaughtError, Consumer<RootError> onRecoverableError) {
        public static RootOptions defaults() { return new RootOptions(null, null, null, null); }
        public RootOptions withIdentifierPrefix(String prefix) { return new RootOptions(prefix, onCaughtError, onUncaughtError, onRecoverableError); }
        public RootOptions withCaughtError(Consumer<RootError> callback) { return new RootOptions(identifierPrefix, callback, onUncaughtError, onRecoverableError); }
        public RootOptions withUncaughtError(Consumer<RootError> callback) { return new RootOptions(identifierPrefix, onCaughtError, callback, onRecoverableError); }
        public RootOptions withRecoverableError(Consumer<RootError> callback) { return new RootOptions(identifierPrefix, onCaughtError, onUncaughtError, callback); }
    }
    /** As {@link #mount(String, ComponentType, Object)}, with root options. */
    public static <P> Root mount(String elementId, ComponentType<P> component, P props, RootOptions options) {
        return mount(elementId, component, props, false, Objects.requireNonNull(options), false);
    }
    /** As {@link #mountStrict(String, ComponentType, Object)}, with root options. */
    public static <P> Root mountStrict(String elementId, ComponentType<P> component, P props, RootOptions options) {
        return mount(elementId, component, props, true, Objects.requireNonNull(options), false);
    }
    private static <P> Root mount(String elementId, ComponentType<P> component, P props, boolean strict) {
        return mount(elementId, component, props, strict, RootOptions.defaults(), false);
    }
    /** React's {@code hydrateRoot}: attaches the component to HTML that
     * {@link ReactServer#renderToString(View)} produced for the same component and props, keeping
     * the existing DOM nodes. The first render must produce the same output as the server did;
     * React reports a difference as a recoverable error and renders that part again. */
    public static <P> Root hydrate(String elementId, ComponentType<P> component, P props) {
        return mount(elementId, component, props, false, RootOptions.defaults(), true);
    }
    /** As {@link #hydrate(String, ComponentType, Object)}, with React's development checks. The
     * server must then have rendered inside {@link #strictMode(Object...)} as well. */
    public static <P> Root hydrateStrict(String elementId, ComponentType<P> component, P props) {
        return mount(elementId, component, props, true, RootOptions.defaults(), true);
    }
    /** As {@link #hydrate(String, ComponentType, Object)}, with root options. The identifier
     * prefix must equal the one given to the server renderer. */
    public static <P> Root hydrate(String elementId, ComponentType<P> component, P props, RootOptions options) {
        return mount(elementId, component, props, false, Objects.requireNonNull(options), true);
    }
    /** As {@link #hydrateStrict(String, ComponentType, Object)}, with root options. */
    public static <P> Root hydrateStrict(String elementId, ComponentType<P> component, P props, RootOptions options) {
        return mount(elementId, component, props, true, Objects.requireNonNull(options), true);
    }
    /** Hydrates the HTML response to a native Server Function submission. formState must be
     * the unchanged Flight-decoded counterpart of the value used by the server renderer;
     * null means no submission. This option is intentionally unavailable on createRoot. */
    public static <P> Root hydrate(String elementId, ComponentType<P> component, P props, RootOptions options, ReactFormState formState) {
        return mount(elementId, component, props, false, Objects.requireNonNull(options), true, formState);
    }
    /** Strict development variant of postback hydration; server and client trees must match. */
    public static <P> Root hydrateStrict(String elementId, ComponentType<P> component, P props, RootOptions options, ReactFormState formState) {
        return mount(elementId, component, props, true, Objects.requireNonNull(options), true, formState);
    }
    @JSFunctor interface ErrorReport extends JSObject { void report(JSObject error, String componentStack); }
    private static ErrorReport report(Consumer<RootError> callback) {
        return callback == null ? null : (error, stack) -> callback.accept(new RootError(throwable(error), stack));
    }
    /** The Java exception behind a JavaScript error, or a stand-in that keeps message and cause. */
    static Throwable throwable(JSObject error) {
        Throwable java = JSExceptions.getJavaException(error);
        if (java != null) return java;
        JSObject cause = errorCause(error);
        return new IllegalStateException(errorMessage(error), cause == null ? null : throwable(cause));
    }
    private static <P> Root mount(String elementId, ComponentType<P> component, P props, boolean strict, RootOptions options, boolean hydrate) {
        return mount(elementId, component, props, strict, options, hydrate, null);
    }
    private static <P> Root mount(String elementId, ComponentType<P> component, P props, boolean strict, RootOptions options, boolean hydrate, ReactFormState formState) {
        Hooks.installRuntime(ReactHooks.INSTANCE);
        NativeTree prepared = new NativeTree();
        JSObject child = NativeTree.materialize(prepared.finish(component(prepared,
                new View.ComponentView<>(component, props, null),
                HotReload.rootPath(Objects.requireNonNull(elementId), component.name()), true, null)));
        JSObject token = HotReload.rootToken(elementId);
        JSObject tree = HotReload.ownedTree(strict ? strict(child) : child, token);
        // hydrateRoot takes the tree at creation; createRoot renders it afterwards.
        JSObject root = createRoot(elementId, hydrate ? tree : null, options.identifierPrefix(),
                report(options.onCaughtError()), report(options.onUncaughtError()), report(options.onRecoverableError()),
                formState == null ? null : formState.value);
        Root owner = new Root(root, elementId);
        HotReload.root(elementId, owner, token);
        if (!hydrate) renderRoot(root, tree);
        return owner;
    }
    /** Owned React root. Closing is idempotent and disposes effects and subscriptions. */
    public static final class Root implements AutoCloseable {
        private JSObject root;
        private final String id;
        private Root(JSObject root, String id) { this.root = root; this.id = id; }
        @Override public void close() { if (root != null) { unmount(root); root = null; HotReload.forgetRoot(id); } }
    }
    /** Convert a view to an opaque native React element for framework-maintained interop bindings. */
    public static JSObject element(View view) {
        return NativeTree.materialize(prepare(view));
    }
    /** Prepare only: the native component must materialize the result after Java unwinds. */
    static JSObject prepare(View view) {
        String path = HotReload.viewPath();
        return prepare(view, path, path);
    }
    /** Framework-only borrowed element from an already decoded Flight value. The adapter
     * checks React.isValidElement; no Java object is recovered from the native payload. */
    static View borrowedElement(JSObject element) { return new NativeElement(element); }
    static View borrowedChild(JSObject value) { return new NativeChild(value); }
    static JSObject prepare(View view, String position, String container) {
        NativeTree tree = new NativeTree();
        return tree.finish(prepare(tree, view, position, container, null));
    }
    static int prepare(NativeTree tree, View view, String position, String container, String replacementKey) {
        if (view == null) return tree.value(null);
        if (HotReload.enabled() && !ReactCreations.neutral()) {
            if (HotReload.bindingRoot() != null)
                return HotViewBindings.prepare(tree, view, position, container, replacementKey);
            return prepareDescription(tree, view, position, container, replacementKey);
        }
        if (replacementKey != null)
            return withKey(tree, prepare(tree, view, position, container, null), replacementKey);
        return ReactCreations.prepare(tree, view, () -> prepareDescription(tree, view, position, container, null));
    }
    static int prepareDescription(NativeTree tree, View view, String position, String container, String replacementKey) {
        String key = replacementKey == null ? Views.key(view) : replacementKey;
        // A keyed wrapper owns the same descendant checkpoint paths after reordering.
        // This is metadata only: never introduce an extra native Fragment boundary.
        String keyedPosition = key == null ? position : HotReload.keyedPosition(container, key);
        return switch (view) {
            case View.Keyed keyed -> prepare(tree, keyed.element(), position, container, replacementKey == null ? keyed.key() : replacementKey);
            case View.Element element -> withKey(tree, tree.element(org.teavm.jso.core.JSString.valueOf(element.tag()),
                    attributes(element.attributes()), children(tree, element.children(), keyedPosition + "/element")), replacementKey);
            case View.Text text -> tree.element(reactType("Fragment"), null,
                    tree.value(org.teavm.jso.core.JSString.valueOf(text.value())));
            case View.Fragment fragment -> withKey(tree, tree.element(reactType("Fragment"), null,
                    children(tree, fragment.children(), keyedPosition + "/fragment")), replacementKey);
            case View.ComponentView<?> component -> component(tree, component, childPath(component.component().name(), key, position, container), false, key);
            case View.ClassComponentView<?,?,?> component -> ReactClasses.prepare(tree, component,
                    childPath(component.component().name(), key, position, container), key);
            case View.ClassPropsView<?,?,?> component -> ReactClasses.prepare(tree, component,
                    childPath(component.component().name(), key, position, container), key);
            case View.Provider<?> provider -> withKey(tree, provider(tree, provider, keyedPosition), replacementKey);
            case View.Empty empty -> tree.value(null);
            // A real array, so React gives the collection one position and matches its items by key.
            case View.Items items -> tree.array(children(tree, items.children(), position + "/items"), items.staticChildren());
            case View.Extension extension -> {
                if (extension instanceof jx.internal.DevelopmentText text) yield developmentText(tree, text.id(), text.fallback());
                if (extension instanceof NativeChild nativeChild) yield tree.value(nativeChild.value());
                if (extension instanceof NativeDescription description) yield withKey(tree, description.build().build(tree, keyedPosition), replacementKey);
                if (extension instanceof NativeElement nativeElement) yield withKey(tree, tree.value(nativeElement.element()), replacementKey);
                if (extension instanceof NativePortal portal) {
                    if (HotReload.enabled() && !ReactCreations.neutral() && HotReload.bindingRoot() != null)
                        yield tree.portal(prepare(tree, portal.child(), position + "/portal", position + "/portal", null),
                                portal.target(), new NativeTree.PortalSlot());
                    JSObject retained = portal.slot().value();
                    if (retained != null) yield tree.value(retained);
                    yield tree.portal(prepare(tree, portal.child(), portal.path(), portal.path(), null),
                            portal.target(), portal.slot());
                }
                throw new IllegalArgumentException("Unsupported React view extension: " + extension.getClass().getName());
            }
        };
    }
    static boolean opaqueElement(View view) { return view instanceof NativeElement; }
    private static String childPath(String name, String key, String position, String container) {
        return ReactCreations.neutral() ? "" : HotReload.childPath(name, key, position, container);
    }
    private static int[] children(NativeTree tree, List<View> views, String container) {
        int[] children = new int[views.size()];
        for (int i = 0; i < children.length; i++) {
            // Text stays a plain string child: title, style, option and textarea accept nothing else.
            children[i] = views.get(i) instanceof View.Empty ? tree.value(null) : views.get(i) instanceof View.Text text
                    ? tree.value(org.teavm.jso.core.JSString.valueOf(text.value()))
                    : prepare(tree, views.get(i), container + "/" + i, container, null);
        }
        return children;
    }
    private static JSObject attributes(Attributes attributes) {
        JSObject result = object();
        for (Attributes.Entry entry : attributes.entries()) {
            if (entry.value() instanceof EventHandler event) setHandler(result, entry.name(), js -> event.handle(new BrowserEvent(js)));
            else if (entry.value() instanceof DomRef ref) setNative(result, "ref", refFunction(REFS, ref, js -> {
                ref.attach(js == null ? null : new BrowserElement(js));
                return null;
            }));
            else if (entry.value() instanceof RefCallback callback) setNative(result, "ref", refFunction(REFS, callback, js -> {
                Runnable cleanup = callback.attach(js == null ? null : new BrowserElement(js));
                return cleanup == null ? null : cleanup::run;
            }));
            else if (entry.value() instanceof FormAction action) setNative(result, entry.name(), Forms.function(action));
            else if (entry.value() instanceof RawHtml raw) setNative(result, entry.name(), rawHtml(raw.html()));
            else if (entry.value() instanceof Style style) {
                JSObject values = object();
                style.properties().forEach((name, value) -> set(values, name, Interop.scalar(value)));
                setNative(result, entry.name(), values);
            } else set(result, entry.name(), Interop.scalar(entry.value()));
        }
        return result;
    }
    private static int developmentText(NativeTree tree, String id, String fallback) {
        JSObject component = developmentTextType();
        return component == null ? tree.value(org.teavm.jso.core.JSString.valueOf(fallback))
                : tree.element(component, developmentTextProps(id, fallback));
    }
    @JSBody(script = "var hot = globalThis.__JX_HOT__; return hot && hot.text ? hot.text.component : null;")
    private static native JSObject developmentTextType();
    @JSBody(params = {"id", "fallback"}, script = "return {id: id, fallback: fallback};")
    private static native JSObject developmentTextProps(String id, String fallback);

    private static <P> int component(NativeTree tree, View.ComponentView<P> view, String path, boolean root, String key) {
        ComponentType<P> descriptor = view.component();
        ScopedRender render = (props, rootToken) -> {
            JSObject frame = HotReload.begin(readPath(props), descriptor.stateSignature(), readRoot(props), rootToken);
            try {
                JSObject result = ReactCreations.render(() -> descriptor.render(Interop.value(readProps(props))));
                HotReload.commit(frame);
                return result;
            } finally { HotReload.end(frame); }
        };
        var propsEqual = descriptor.propsEqual();
        Compare compare = propsEqual == null ? null : (previous, next) -> propsEqual.test(Interop.value(previous), Interop.value(next));
        return tree.element(function(COMPONENTS, descriptor, render, compare, descriptor.name(), NativeTree.MATERIALIZE, HotReload.enabled()),
                componentProps(view.props(), key, path, root));
    }
    private static <T> int provider(NativeTree tree, View.Provider<T> provider, String path) {
        return tree.element(providerType(context(provider.context())),
                providerProps(provider.value(), Interop.scalar(provider.value())),
                children(tree, provider.children(), path + "/provider"));
    }
    static int withKey(NativeTree tree, int element, String key) {
        return key == null ? element : tree.copy(element, keyProps(key));
    }
    static JSObject context(Context<?> context) { return cachedContext(CONTEXTS, context, context.defaultValue()); }

    private static final class BrowserElement implements DomElement {
        final JSObject element;
        BrowserElement(JSObject element) { this.element = element; }
        @Override public void focus() { focus(element); }
        @Override public String value() { return value(element); }
        @Override public void setValue(String value) { setValue(element, Objects.requireNonNull(value)); }
        @Override public String tagName() { return text(element, "tagName"); }
        @Override public String textContent() { return text(element, "textContent"); }
        @JSBody(params = {"element", "value"}, script = "element.value = value;") private static native void setValue(JSObject element, String value);
        @JSBody(params = "element", script = "element.focus();") private static native void focus(JSObject element);
        @JSBody(params = "element", script = "return element.value == null ? '' : String(element.value);") private static native String value(JSObject element);
    }

    private static final class BrowserTarget implements EventTarget {
        // Native nodes are weak keys; neither the cache nor a rebuilt TeaVM
        // generation owns the application's DOM lifetime.
        private static final JSObject TARGETS = weakMap();
        private final JSObject element;
        BrowserTarget(JSObject element) { this.element = element; }
        static BrowserTarget of(JSObject element) {
            Object existing = lookup(TARGETS, element);
            if (existing instanceof BrowserTarget target) return target;
            if (existing != null) throw new IllegalStateException("Invalid native event target mapping");
            BrowserTarget target = new BrowserTarget(element);
            remember(TARGETS, element, target);
            return target;
        }
        @Override public String tagName() { return text(element, "tagName"); }
        @Override public String id() { return text(element, "id"); }
        @Override public String value() { return text(element, "value"); }
        @Override public boolean checked() { return flag(element, "checked"); }
        @Override public List<FormData.File> files(int maxFiles) { return FileSnapshots.capture(selectedFiles(element), maxFiles); }
        @Override public String attribute(String name) { return attribute(element, name); }
        @Override public double currentTime() { return number(element, "currentTime"); }
        @Override public boolean paused() { return flag(element, "paused"); }
        @JSBody(params = {"element", "name"}, script = "var value = element.getAttribute ? element.getAttribute(name) : null; return value == null ? '' : String(value);") private static native String attribute(JSObject element, String name);
        @JSBody(params = "element", script = """
            // A form can expose a named control as form.files. Only the input's native
            // getter denotes a selection; its brand check also accepts other realms.
            try { return Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'files').get.call(element); }
            catch (error) { if (error instanceof TypeError) return null; throw error; }
            """)
        private static native JSObject selectedFiles(JSObject element);
        @JSBody(params = {"cache", "element"}, script = "return cache.get(element) || null;")
        private static native Object lookup(JSObject cache, JSObject element);
        @JSBody(params = {"cache", "element", "target"}, script = "cache.set(element, target);")
        private static native void remember(JSObject cache, JSObject element, Object target);
    }

    private static final class BrowserEvent implements Event {
        private final JSObject event;
        BrowserEvent(JSObject event) { this.event = event; }
        @Override public String type() { return text(event, "type"); }
        @Override public EventTarget target() { return target("target"); }
        @Override public EventTarget currentTarget() { return target("currentTarget"); }
        @Override public EventTarget relatedTarget() { return target("relatedTarget"); }
        @Override public double timeStamp() { return number(event, "timeStamp"); }
        @Override public boolean bubbles() { return flag(event, "bubbles"); }
        @Override public boolean cancelable() { return flag(event, "cancelable"); }
        @Override public int eventPhase() { return (int) number(event, "eventPhase"); }
        @Override public boolean isTrusted() { return flag(event, "isTrusted"); }
        @Override public String targetValue() { return targetValue(event); }
        @Override public boolean targetChecked() { return targetChecked(event); }
        @Override public boolean shiftKey() { return flag(event, "shiftKey"); }
        @Override public boolean altKey() { return flag(event, "altKey"); }
        @Override public boolean ctrlKey() { return flag(event, "ctrlKey"); }
        @Override public boolean metaKey() { return flag(event, "metaKey"); }
        @Override public String key() { return text(event, "key"); }
        @Override public String code() { return text(event, "code"); }
        @Override public boolean repeat() { return flag(event, "repeat"); }
        @Override public int button() { return (int) number(event, "button"); }
        @Override public int buttons() { return (int) number(event, "buttons"); }
        @Override public double clientX() { return number(event, "clientX"); }
        @Override public double clientY() { return number(event, "clientY"); }
        @Override public double pageX() { return number(event, "pageX"); }
        @Override public double pageY() { return number(event, "pageY"); }
        @Override public int detail() { return (int) number(event, "detail"); }
        @Override public int pointerId() { return (int) number(event, "pointerId"); }
        @Override public String pointerType() { return text(event, "pointerType"); }
        @Override public boolean isPrimary() { return flag(event, "isPrimary"); }
        @Override public double pressure() { return number(event, "pressure"); }
        @Override public double deltaX() { return number(event, "deltaX"); }
        @Override public double deltaY() { return number(event, "deltaY"); }
        @Override public int deltaMode() { return (int) number(event, "deltaMode"); }
        @Override public java.util.List<Touch> touches() { return touches("touches"); }
        @Override public java.util.List<Touch> changedTouches() { return touches("changedTouches"); }
        @Override public String data() { return text(event, "data"); }
        @Override public String transferData(String format) { return transferData(event, java.util.Objects.requireNonNull(format)); }
        @Override public void setTransferData(String format, String value) { setTransferData(event, java.util.Objects.requireNonNull(format), java.util.Objects.requireNonNull(value)); }
        @Override public List<FormData.File> transferFiles(int maxFiles) { return FileSnapshots.capture(transferFiles(event), maxFiles); }
        @Override public DropEffect dropEffect() { return DropEffect.fromNative(dragValue(dragTransfer(event), "dropEffect")); }
        @Override public EffectAllowed effectAllowed() { return EffectAllowed.fromNative(dragValue(dragTransfer(event), "effectAllowed")); }
        @Override public void setDropEffect(DropEffect value) { setDragValue("dropEffect", java.util.Objects.requireNonNull(value).keyword()); }
        @Override public void setEffectAllowed(EffectAllowed value) { setDragValue("effectAllowed", java.util.Objects.requireNonNull(value).keyword()); }
        @Override public String animationName() { return text(event, "animationName"); }
        @Override public String propertyName() { return text(event, "propertyName"); }
        @Override public double elapsedTime() { return number(event, "elapsedTime"); }
        @Override public void preventDefault() { preventDefault(event); }
        @Override public void stopPropagation() { stopPropagation(event); }
        @Override public boolean defaultPrevented() { return flag(event, "defaultPrevented"); }
        @Override public boolean isDefaultPrevented() { return isDefaultPrevented(event); }
        @Override public boolean isPropagationStopped() { return isPropagationStopped(event); }
        private EventTarget target(String name) {
            JSObject element = member(event, name);
            return element == null ? null : BrowserTarget.of(element);
        }
        private java.util.List<Touch> touches(String name) {
            int count = touchCount(event, name);
            java.util.List<Touch> result = new java.util.ArrayList<>(count);
            for (int index = 0; index < count; index++) {
                result.add(new Touch((int) touchNumber(event, name, index, "identifier"),
                        touchNumber(event, name, index, "clientX"), touchNumber(event, name, index, "clientY")));
            }
            return java.util.List.copyOf(result);
        }
        private void setDragValue(String name, String value) {
            JSObject transfer = dragTransfer(event);
            if (transfer == null) throw new IllegalStateException("This event has no drag transfer");
            setDragValue(transfer, name, value);
        }
        @JSBody(params = "event", script = "return event.target && event.target.value != null ? String(event.target.value) : '';") private static native String targetValue(JSObject event);
        @JSBody(params = "event", script = "return !!(event.target && event.target.checked);") private static native boolean targetChecked(JSObject event);
        @JSBody(params = {"event", "name"}, script = "var value = event[name]; return value && typeof value === 'object' ? value : null;") private static native JSObject member(JSObject event, String name);
        @JSBody(params = {"event", "name"}, script = "var list = event[name]; return list && typeof list.length === 'number' ? list.length : 0;") private static native int touchCount(JSObject event, String name);
        @JSBody(params = {"event", "name", "index", "field"}, script = "var value = event[name][index][field]; return typeof value === 'number' ? value : 0;") private static native double touchNumber(JSObject event, String name, int index, String field);
        @JSBody(params = {"event", "format"}, script = "var transfer = event.clipboardData || event.dataTransfer; return transfer ? String(transfer.getData(format) || '') : '';") private static native String transferData(JSObject event, String format);
        @JSBody(params = {"event", "format", "value"}, script = "var transfer = event.clipboardData || event.dataTransfer; if (transfer) transfer.setData(format, value);") private static native void setTransferData(JSObject event, String format, String value);
        @JSBody(params = "event", script = "var transfer = event.clipboardData || event.dataTransfer; return transfer && transfer.files != null ? transfer.files : null;")
        private static native JSObject transferFiles(JSObject event);
        @JSBody(params = "event", script = "return event.dataTransfer == null ? null : event.dataTransfer;")
        private static native JSObject dragTransfer(JSObject event);
        @JSBody(params = {"transfer", "name"}, script = "return transfer === null ? null : Object.getOwnPropertyDescriptor(DataTransfer.prototype, name).get.call(transfer);")
        private static native String dragValue(JSObject transfer, String name);
        @JSBody(params = {"transfer", "name", "value"}, script = "Object.getOwnPropertyDescriptor(DataTransfer.prototype, name).set.call(transfer, value);")
        private static native void setDragValue(JSObject transfer, String name, String value);
        @JSBody(params = "event", script = "event.preventDefault();") private static native void preventDefault(JSObject event);
        @JSBody(params = "event", script = "event.stopPropagation();") private static native void stopPropagation(JSObject event);
        @JSBody(params = "event", script = "return event.isDefaultPrevented();") private static native boolean isDefaultPrevented(JSObject event);
        @JSBody(params = "event", script = "return event.isPropagationStopped();") private static native boolean isPropagationStopped(JSObject event);
    }
    @JSBody(params = {"object", "name"}, script = "var value = object[name]; return value == null ? '' : String(value);") private static native String text(JSObject object, String name);
    @JSBody(params = {"object", "name"}, script = "var value = object[name]; return typeof value === 'number' && isFinite(value) ? value : 0;") private static native double number(JSObject object, String name);
    @JSBody(params = {"object", "name"}, script = "return !!object[name];") private static native boolean flag(JSObject object, String name);
    @JSBody(script = "return new WeakMap();") private static native JSObject weakMap();
    // One function per ref object or callback, so React re-attaches only when the ref itself changes.
    @JSBody(params = {"cache", "ref", "attach"}, script = "var fn = cache.get(ref); if (!fn) { fn = function(node) { var cleanup = attach(node); return cleanup === null ? undefined : cleanup; }; cache.set(ref, fn); } return fn;") private static native JSObject refFunction(JSObject cache, Object ref, Attach attach);
    @JSBody(params = {"render", "materialize", "name"}, script = "var fn = function(props) { return materialize(render(props)); }; Object.defineProperty(fn, 'name', {value: name, configurable: true}); fn.displayName = name; return fn;")
    private static native JSObject nativeFunction(Render render, JSObject materialize, String name);
    @JSBody(params = {"materialize", "hot"}, script = "function Boundary(props) { React.Component.call(this, props); this.state = {error: null}; } Boundary.prototype = Object.create(React.Component.prototype); Boundary.prototype.constructor = Boundary; if (hot) Boundary.contextType = globalThis.__JX_HOT__.classRootContext; Boundary.getDerivedStateFromError = function(error) { return {error: error}; }; Boundary.prototype.render = function() { return this.state.error === null ? this.props.children : materialize(this.props.fallback(this.state.error, hot ? this.context : null)); }; return Boundary;", imports = @JSBodyImport(alias = "React", fromModule = "react"))
    private static native JSObject boundaryType(JSObject materialize, boolean hot);
    @JSBody(params = "fallback", script = "return {fallback: fallback};") private static native JSObject boundaryProps(FailureView fallback);
    @JSBody(params = {"id", "onRender"}, script = "return {id: id, onRender: function(id, phase, actual, base, start, commit) { onRender(id, phase, actual, base, start, commit); }};") private static native JSObject profilerProps(String id, OnRender onRender);
    @JSBody(params = "action", script = "React.startTransition(function() { action(); });", imports = @JSBodyImport(alias = "React", fromModule = "react")) private static native void startTransitionNative(Detach action);
    @JSBody(script = "return document.body;") private static native JSObject body();
    @JSBody(params = "action", script = "ReactDOM.flushSync(function() { action(); });", imports = @JSBodyImport(alias = "ReactDOM", fromModule = "react-dom")) private static native void flushSyncNative(Detach action);
    @JSBody(params = "error", script = "return String(error && error.message || error);") private static native String errorMessage(JSObject error);
    @JSBody(params = {"type", "props"}, script = "return React.createElement(type, props);", imports = @JSBodyImport(alias = "React", fromModule = "react")) private static native JSObject external(JSObject type, JSObject props);
    @JSBody(script = "return {};") private static native JSObject object();
    @JSBody(params = {"object", "name", "value"}, script = "object[name] = value;") private static native void set(JSObject object, String name, JSObject value);
    @JSBody(params = {"object", "name", "value"}, script = "object[name] = value;") private static native void setNative(JSObject object, String name, JSObject value);
    @JSBody(params = {"object", "name", "handler"}, script = "object[name] = handler;") private static native void setHandler(JSObject object, String name, Handler handler);
    // A memoized descriptor becomes React.memo. The comparison also requires the same hot-reload
    // position, which is part of the native props but not of the component's own props.
    @JSBody(params = {"cache", "descriptor", "render", "compare", "name", "materialize", "hot"}, script = "var fn = cache.get(descriptor); if (!fn) { fn = function(props) { var root = hot ? React.useContext(globalThis.__JX_HOT__.classRootContext) : null; return materialize(render(props, root)); }; Object.defineProperty(fn, 'name', {value: name, configurable: true}); fn.displayName = name; if (compare) fn = React.memo(fn, function(previous, next) { return previous.jxPath === next.jxPath && previous.jxRoot === next.jxRoot && compare(previous.value, next.value); }); cache.set(descriptor, fn); } return fn;", imports = @JSBodyImport(alias = "React", fromModule = "react")) private static native JSObject function(JSObject cache, Object descriptor, ScopedRender render, Compare compare, String name, JSObject materialize, boolean hot);
    @JSBody(params = {"cache", "descriptor", "value"}, script = "var context = cache.get(descriptor); if (!context) { context = React.createContext(value); context.jxProvider = function(props) { var stable = React.useMemo(function() { return props.value; }, [props.identity]); return React.createElement(context.Provider, {value: stable}, props.children); }; cache.set(descriptor, context); } return context;", imports = @JSBodyImport(alias = "React", fromModule = "react")) private static native JSObject cachedContext(JSObject cache, Object descriptor, Object value);
    @JSBody(params = {"props", "key", "path", "root"}, script = "var values = {value: props, jxPath: path, jxRoot: root}; if (key !== null) values.key = key; return values;") private static native JSObject componentProps(Object props, String key, String path, boolean root);
    @JSBody(params = "props", script = "return props.value;") private static native Object readProps(JSObject props);
    @JSBody(params = "props", script = "return props.jxPath;") private static native String readPath(JSObject props);
    @JSBody(params = "props", script = "return !!props.jxRoot;") private static native boolean readRoot(JSObject props);
    @JSBody(params = "name", script = "return React[name];", imports = @JSBodyImport(alias = "React", fromModule = "react")) private static native JSObject reactType(String name);
    @JSBody(params = "key", script = "return {key: key};") private static native JSObject keyProps(String key);
    @JSBody(params = "element", script = "return element.key == null ? null : String(element.key);") private static native String nativeKey(JSObject element);
    @JSBody(params = "context", script = "return context.jxProvider;") private static native JSObject providerType(JSObject context);
    @JSBody(params = {"value", "identity"}, script = "return {value: value, identity: identity};") private static native JSObject providerProps(Object value, JSObject identity);
    @JSBody(params = "error", script = "var cause = error && error.cause; return cause && typeof cause === 'object' ? cause : null;") private static native JSObject errorCause(JSObject error);
    @JSBody(params = {"elementId", "tree", "prefix", "caught", "uncaught", "recoverable", "formState"}, script = "var element = document.getElementById(elementId); if (!element) throw new Error('Missing React root: ' + elementId);"
            + " var stack = function(info) { return info && info.componentStack ? String(info.componentStack) : ''; };"
            + " var options = {}; if (prefix !== null) options.identifierPrefix = prefix;"
            + " if (formState !== null) { if (tree === null) throw new TypeError('Form state requires hydration'); options.formState = formState; }"
            + " if (caught) options.onCaughtError = function(error, info) { caught(error, stack(info)); };"
            + " if (recoverable) options.onRecoverableError = function(error, info) { recoverable(error, stack(info)); };"
            + " var hot = globalThis.__JX_HOT__; var hotFail = hot && hot.enabled && typeof hot.fail === 'function' ? hot.fail : null;"
            // The hot-reload overlay hears of uncaught errors first; without an application callback the error is still reported to the browser.
            + " if (uncaught || hotFail || (hot && hot.enabled)) options.onUncaughtError = function(error, info) { if (hotFail) hotFail(error); if (uncaught) uncaught(error, stack(info)); else if (typeof reportError === 'function') reportError(error); else console.error(error); };"
            + " return tree === null ? ReactDOM.createRoot(element, options) : ReactDOM.hydrateRoot(element, tree, options);", imports = @JSBodyImport(alias = "ReactDOM", fromModule = "react-dom/client"))
    private static native JSObject createRoot(String elementId, JSObject tree, String prefix, ErrorReport caught, ErrorReport uncaught, ErrorReport recoverable, JSObject formState);
    @JSBody(params = "mode", script = "return {mode: mode};") private static native JSObject activityProps(String mode);
    @JSBody(params = "type", script = "React.addTransitionType(type);", imports = @JSBodyImport(alias = "React", fromModule = "react")) private static native void addTransitionTypeNative(String type);
    @JSBody(params = "form", script = "ReactDOM.requestFormReset(form);", imports = @JSBodyImport(alias = "ReactDOM", fromModule = "react-dom")) private static native void requestFormResetNative(JSObject form);
    @JSFunctor interface PromiseAction extends JSObject { JSObject run(); }
    @JSBody(params = "action", script = "React.startTransition(function() { return action(); });", imports = @JSBodyImport(alias = "React", fromModule = "react")) private static native void startTransitionPromiseNative(PromiseAction action);
    @JSBody(params = "html", script = "return {__html: html};") private static native JSObject rawHtml(String html);
    @JSBody(params = "child", script = "return React.createElement(React.StrictMode, null, child);", imports = @JSBodyImport(alias = "React", fromModule = "react")) private static native JSObject strict(JSObject child);
    @JSBody(params = {"root", "child"}, script = "root.render(child);") private static native void renderRoot(JSObject root, JSObject child);
    @JSBody(params = "root", script = "root.unmount();") private static native void unmount(JSObject root);
}
