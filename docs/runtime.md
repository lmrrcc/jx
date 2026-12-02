# Browser runtime contracts

JX applications execute as Java compiled by javac and TeaVM 0.16.0 into JavaScript,
using React and React DOM 19.3.1. Java 25 is the source baseline. `jx-core` contains
Java view descriptions and contracts; `jx-react` converts those descriptions to
actual React elements. React invokes components, owns hook slots, reconciles keys,
commits DOM updates, and schedules effects. There is no alternate renderer.

## Server bootstrap and CSP

For request-time rendering, `ReactServer.StreamOptions.withNonce(String)` sets
the script nonce; `withNonces(new ReactServer.Nonces(scriptNonce, styleNonce))`
selects React's separate script/style contract. The HTTP host generates fresh
nonces and sends the matching CSP header. Managed style elements must also carry
the matching style nonce in their props. These options do not rewrite arbitrary
element props. `withBootstrapScriptContent(String)` accepts trusted framework
bootstrap source; it must not contain concatenated untrusted request data.

The original four-argument options constructor remains supported; the record
shape has expanded. All `ReactStatic` prerender methods reject nonce-bearing
options because their HTML can be reused. See the [bootstrap evidence](evidence/server-bootstrap.md)
for the tested Node/Chrome contract, the upstream classic-preload nonce defect,
and the remaining streaming/resume/production qualification.

## Server resource headers

Initial streaming and prerendering accept `StreamOptions.withHeaders` and
`withMaxHeadersLength`. The callback receives immutable `ResourceHeaders` with a
nullable Link field. The optional positive budget is in UTF-16 code units. The
host owns sending headers and handling failures: a thrown callback reaches
`onError` while React may continue the body. Resume rejects these initial-only
options. See the [contract and qualification status](evidence/server-resource-headers.md).

Initial render/prerender can also emit a typed `ImportMap` before bootstrap
modules using `withImportMap`. Imports, scopes and integrity metadata are copied
and bounded; the browser owns resolution and integrity enforcement. Resume
rejects a replacement map. See the [contract and pending qualification](evidence/server-import-map.md).

## Components and ownership

Declare a `ComponentType<Props>` once, normally as a static final descriptor. Compose
children through `Views.component`, rather than calling a child's `render` method.
The compiler generates descriptors for `.jx` components. A descriptor maps to a
stable native React function through a WeakMap. A mounted instance owns its state;
the descriptor does not hold application state. Native Java props remain opaque,
typed Java objects rather than being serialized to JSON.

`React.mount("root", APP, props)` returns an owned, idempotently closable root.
`mountStrict` enables React development checks. All runtime calls run on the
browser main thread. `Hooks` installs one renderer per compiled Java runtime and
has no JVM hook emulation. Hook calls must keep the same unconditional order in
components and custom hooks; source diagnostics are practical checks, not a proof
of arbitrary Java control flow.

## Native Java class components

The explicit class runtime creates actual native `React.Component` or
`React.PureComponent` subclasses. Each mounted native instance owns one Java peer;
React owns reconciliation, state queues, shallow merging, commit callbacks and
lifecycle ordering. This is an additional runtime API; functional components and
hooks remain the default authoring model, and `jx.Component` remains the annotation.

Direct native classes can now be authored in `.jx` with `@Component`, public
Props/state records, an ordinary Props constructor and an instance `render()`.
The compiler generates the stable native descriptor, checked schemas and an
immutable `statePatch().withCount(value).build()` API. See the
[class authoring contract](language.md#native-class-components) and
[AuthoredCounter.jx](../tests/conformance/src/main/jx/jx/conformance/cases/AuthoredCounter.jx).
The lower-level alternative is to declare a stable `ClassComponentType<P,S,C>` once and compose it through
`Views.component(type, props, key, ref)`. Extend `ClassComponent<P,S,X>` for ordinary
classes or `PureComponent<P,S,X>` for native shallow comparison. `P` and `S` are
immutable values; `X` is the typed snapshot passed from `getSnapshotBeforeUpdate`
to `componentDidUpdate`. Descriptors explicitly select lifecycle support.
Constructors, render methods and state updaters must be pure and cannot call
hooks. Rendering may return null while retaining the class instance. Initial
props must be non-null. State is non-null unless the descriptor explicitly uses
`withNullableState()`; direct `.jx` authoring has an explicit
[`@NullableState` marker](language.md#explicit-nullable-and-sparse-class-state).

`ClassSchema<T>` declares each field's name, accessor, value type and a checked
constructor. Required fields become native own properties; optional state fields
use `Presence` to distinguish absent, own undefined and defined values. Thus
`PureComponent` uses React's comparison of those fields rather than an
opaque aggregate record. Scalars follow the browser representation rules below;
nested Java objects retain identity, even when their record values compare equal.
Schema validation rejects duplicate fields, wrong schema ownership and invalid
values. The current conservative reserved-name rule applies to both props and
state, including props-only names such as `key` and `ref`.

`StatePatch<S>` is immutable and belongs to one state schema. An omitted field is
unchanged; a present nullable field can be set to null. An empty patch is an empty
object update, while a functional updater returning null requests no update.
The direct patch overload also accepts a typed null patch and preserves pending
state. Its optional callback still runs after commit; other queued updates,
props, context or derived state may still cause a render. A null updater function
is rejected. Because Java has both patch and updater overloads, use a typed
`StatePatch<Model>` null value rather than an ambiguous `setState(null)` call.
This does not itself allow null initial props or state; nullable aggregate state
requires the separate descriptor opt-in. The compiling
[NullPatchCounter.jx](../tests/conformance/src/main/jx/jx/conformance/cases/NullPatchCounter.jx)
consumer exercises queue order, callback timing and snapshot identity.
`setState` queues a patch or a pure function of pending state and next props.
Optional callbacks run after commit. `forceUpdate` uses React's native operation
and bypasses `shouldComponentUpdate`. The peer's `props()` and `state()` read the
current native values even when rendering was skipped, and repeated reads of the
same current snapshot retain decoded value identity. Historical aggregate identity
across discarded work or simulated unmounts is not qualified.

`ClassRef<C>` identifies the concrete Java peer through a checked decoder. Keep
the ref stable; `current()` is null before attachment and after detachment. The
class peer and its resources belong to that mounted instance. All calls run on
the browser main thread. Class state resets unless the descriptor opts into the
partial [commit journal](evidence/class-checkpoint-journal.md); opaque peers never
cross TeaVM generations. Complete class checkpoint support remains R-28-04 work.

Compiling consumers are
[`ClassRuntime`](../tests/conformance/src/main/java/jx/conformance/cases/ClassRuntime.java)
and [`ClassKeyed`](../tests/conformance/src/main/java/jx/conformance/cases/ClassKeyed.java).
The first covers queued updates, omitted/null fields, commit snapshots and
callbacks, skipped rendering, forceUpdate, null output, instance refs and native
Pure comparisons. The second exercises keyed reordering of two Pure peers and
checks DOM, class-ref and state retention without additional renders.
See [the class-component decision](decisions/0006-java-class-components.md) for
the API boundary and remaining R-28 slices.

Local evidence on 25 November: the package passes 34 core, 41 compiler and 15
Maven-plugin tests. The earlier `class-runtime` focused run passed all eight
React/JX projects; interactive assertions ran in client, hydrate and lazy modes,
while static mode compared initial HTML. The complete bench including
`ClassKeyed`, integrated over SSR merge `7759933`, passes 825 checks, with 151
skipped across 122 case IDs: client 120 reference / 119 JX, hydrate 92 per side,
static 98 per side and lazy 103 per
side. Both class cases pass all eight projects. Their two new declared pair
witnesses bring this branch's evidence to 54 / 5,460 active pairs; activating
`PureComponent` expands the candidate universe. This count follows this branch's
feature and case inventory. All three scoped mutants were killed after the
unmutated scratch baseline passed, with zero survivors or unusable mutants.
PR [#48](https://github.com/lmrrcc/jx/pull/48) merged as `ccfcb2d` after the local
14-step gate and both Verify checks passed. These Chrome checks do not close
R-28: native editor qualification, advanced
lifecycles, class context, the remaining option matrix and class checkpoints are
not yet qualified.

R-28-02a adds the `class-authoring` consumer through the generated syntax. Its
focused run passes all eight React/JX projects, including initial static HTML
equality; package checks pass 34 core, 48 compiler and 15 Maven-plugin tests, and
the language-server reactor passes 10 protocol tests. The compiler tests compile
the real core API with javac, exercise static patch initialization and verify
source-mapped type errors. LSP tests cover cross-file class/prop navigation and
typed class-ref completion without changing functional ref props. After rebase
onto PR #48's merge `ccfcb2d`, the complete integrated bench passes 833 checks,
with 151 skipped across 123 cases: client 121 reference / 120 JX, hydrate 93 per
side, static 99 per side and lazy 104 per side. Both recorded TSVs come from that
complete run. Pair evidence stays 54 / 5,460; this compiler consumer adds no pair
witnesses. The `class-authoring-snapshot-lost` mutant was killed by the authored
class case after the unmutated scratch baseline passed: 1 killed, 0 survived,
0 unusable. The three runtime mutants already passed in R-28-01. Authoring
[PR #50](https://github.com/lmrrcc/jx/pull/50) merged as `3e1db97` after the local
15-step gate and both Verify checks passed. No native IDE or human qualification
is implied.

Explicit class descriptors can select one native React context with
`ClassComponentType.normalWithContext` or `pureWithContext`. The factory receives
the initial props and a typed `Supplier<T>` reading the instance's current
context. It can read that value in the constructor, rendering, lifecycle callbacks
and event handlers. React's actual `contextType` owns updates, including changes
that bypass Pure or false should-update bailouts. Missing providers use the
context default; explicit null and Java reference identity are preserved.

The compiling [`ClassContextCase`](../tests/conformance/src/main/java/jx/conformance/cases/ClassContextCase.java)
checks those contracts, Activity hide/show with state updated while hidden, and
context during cleanup. Retaining a peer or its reader retains the native
instance and its last context after unmount; this API makes no disposal promise.
Package tests pass 37 core, 48 compiler and 15 Maven-plugin checks. The complete
integrated bench over utility merge `8fdbed0` passes 855 checks, with 169 skipped
across 128 cases: client 126 reference / 125 JX, hydrate 95, static 101 and lazy
106 per side. The context and three existing class cases pass all eight projects.
No new pair witness is claimed. The captured-context mutant was killed by
`class-context` in client, hydration and lazy modes after a passing scratch
baseline: 1 killed, 0 survived, 0 unusable. [PR #53](https://github.com/lmrrcc/jx/pull/53)
merged as `198c0b8` after the 15-step local gate and both Verify checks passed on
`30a8911`. Direct `.jx` context declarations are supported by the
[class authoring contract](language.md#native-class-components). Preserved class
hot state remains separate work.

### Next context in class update policies

`descriptor.withContextShouldUpdate(context, policy)` supplies React's pending
props, state and third `nextContext` argument to a typed callback. The callback
also receives the current Java peer, whose `props()`, `state()` and constructor
context reader still expose the current instance values during this decision.
Declare the returned descriptor once to preserve component identity.
The context must be the same `Context<T>` instance declared by that descriptor;
the pending value may be null.

This policy takes precedence over the peer's two-argument
`shouldComponentUpdate` override. It is pure, may be repeated or discarded, and
must not schedule updates or perform effects. Initial mounting and `forceUpdate`
bypass the policy; native provider changes can still cause rendering after a
false result. Pure descriptors may also declare a custom two-argument override
or typed context policy. The native class still extends `React.PureComponent`,
but the custom decision takes precedence over its usual shallow comparison.
React's development warning for this combination remains visible. Without a
custom policy, native Pure comparison is unchanged. See the compiling
[ClassPurePolicy.jx](../tests/conformance/src/main/jx/jx/conformance/cases/ClassPurePolicy.jx)
consumer for both forms and their skip/force/context behavior.

The compiling
[`ClassNextContext`](../tests/conformance/src/main/java/jx/conformance/cases/ClassNextContext.java)
consumer exercises both descriptor and authored forms, current/pending value
separation, nullable context, legacy-override precedence and retained DOM identity.
Its focused evidence is recorded in the
[class decision](decisions/0006-java-class-components.md#r-28-03e-typed-next-context-update-policy--25-november-2026);
the integrated gate and native IDE qualification remain separate checks.

### Native deprecated and UNSAFE class lifecycles

Manual descriptors can declare the six native callbacks independently with
`Lifecycle.WILL_MOUNT`, `UNSAFE_WILL_MOUNT`, `WILL_RECEIVE_PROPS`,
`UNSAFE_WILL_RECEIVE_PROPS`, `WILL_UPDATE` and `UNSAFE_WILL_UPDATE`. Override
the corresponding protected Java methods on `ClassComponent`. The deprecated
and `UNSAFE_` spellings are distinct: when both are present, React may invoke both.

For typed pending context, compose `withContextWillReceiveProps(context, variant,
callback)` or `withContextWillUpdate(context, variant, callback)`, choosing
`LegacyVariant.DEPRECATED` or `UNSAFE`. The context must be the exact instance
declared by the descriptor. A policy replaces only the selected peer callback;
the other spelling and all descriptor settings survive. Keep the returned
descriptor stable across renders. Current props, state and context remain on
the peer while callback arguments describe pending values.

React owns scheduling, state queues, warnings and suppression by modern
derived-props/snapshot methods. These callbacks are render-phase work, may be
repeated or discarded, and are not places to acquire external resources.
`componentWillUpdate` must not schedule state updates. Use committed lifecycle
methods for effects. React 19's removed legacy context API is not introduced.

The compiling [ClassLegacy consumer](../tests/conformance/src/main/java/jx/conformance/cases/ClassLegacy.java)
and [evidence contract](evidence/class-legacy-lifecycles.md) cover both spellings,
queued updates, Pure/SCU decisions, modern suppression, abandoned suspended
mounts and server traces. Direct `.jx` declarations and typed overloads have
separate [compiler evidence](evidence/class-legacy-lifecycles.md#direct-jx-authoring--r-28-03h2b),
including composition with defaults. Neither slice adds a checkpoint guarantee
or establishes native IDE qualification.

### Updating defaults on a class identity

`descriptor.setDefaultProps(input)` updates the public native constructor defaults
while keeping the descriptor and mounted class identities. Passing null removes
defaults; a null property inside `ClassProps` remains an explicit property value.
The call itself schedules no render. Use it on the renderer thread outside render
and pure updater functions. This is type-wide configuration and must not contain
per-request or per-user state in a shared server module.

`withDefaultProps` and the other descriptor modifiers still produce new identities,
copying the current defaults. Their subsequent mutations are independent. Existing
element props are not rewritten: React decides whether unresolved inputs need the
current defaults when it processes a later update. Its public constructor property
is assigned before the Java metadata snapshot changes. An invalid schema, locked
property or foreign accessor is rejected without changing that Java snapshot or
invoking a foreign setter. The renderer does not retain mounted instances through
the type's defaults adapter.

This runtime slice and its compiling Java consumer are **prepared, unqualified**;
see [live defaults evidence](evidence/class-live-defaults.md). It does not translate
ordinary assignment to a `.jx` static field into a renderer update, and adds no
checkpoint or browser-compatibility claim before qualification.

### State derived from class props

`descriptor.withDerivedStateFromProps((nextProps, pendingState) -> patch)` adds
React's native static `getDerivedStateFromProps`. It returns a distinct
descriptor, so declare the result once to keep component identity stable.
Existing context, factory, Pure and lifecycle settings are preserved.

React evaluates the callback after construction and queued state updates, before
should-update or Pure comparison. It can repeat or discard the calculation.
The callback has no peer instance and must remain pure: no hooks, external effects
or scheduled updates. Return a patch belonging to the descriptor's state schema,
or null to leave pending state unchanged. Omitted fields survive; explicitly
nullable fields can become null. An empty patch remains an object merge.

The compiling [`ClassDerivedProps`](../tests/conformance/src/main/java/jx/conformance/cases/ClassDerivedProps.java)
consumer exercises initialization, local/prop-driven changes, skipped rendering,
force updates, Pure bailouts and previous-DOM snapshots. The
[class decision](decisions/0006-java-class-components.md#r-28-03b-derived-state-from-props--25-november-2026)
records evidence and remaining qualification. Explicit descriptors and authored
static lifecycle declarations share this runtime contract. Browser error-boundary
qualification is described below; complete class hot checkpoints remain open.
Initial state may be null only with the explicit nullable descriptor opt-in.

### Class error boundaries

`descriptor.withDerivedStateFromError(error -> patch)` installs React's actual
static error-state derivation. Like prop derivation, it creates a new descriptor
and performs pure render-phase work that React can repeat. Return a patch from
the descriptor's state schema, or null for no derived state change.

Enable `Lifecycle.CATCH` to receive
`componentDidCatch(Throwable, ComponentErrorInfo)` after React commits the
fallback. Reporting and logging belong there. The
[`ClassErrorLifecycle` consumer](../tests/conformance/src/main/java/jx/conformance/cases/ClassErrorLifecycle.java)
demonstrates descendant render, derived-props and commit failures, recovery,
keyed reset, and the boundary's own render/event exclusions.

Compiled Java failures retain their original `Throwable` identity. A foreign
JavaScript throw is exposed as `ReactError`, preserving its borrowed native value
and distinguishing null from undefined. The wrapper itself has no stable identity
promise. Its optional message/stack projection reads own string data properties;
it does not invoke accessors or reconstruct Java source traces. Retaining the
error can retain the foreign object graph. `ComponentErrorInfo.componentStack()`
contains React's original component-stack string, which may be empty.

The [class decision](decisions/0006-java-class-components.md#r-28-03c-native-error-lifecycle--25-november-2026)
records the tested cases and diagnostic limits. Direct `.jx` lifecycle declarations
use the same typed runtime, as demonstrated by
[AuthoredLifecycle.jx](../tests/conformance/src/main/jx/jx/conformance/cases/AuthoredLifecycle.jx).
Production diagnostics and server-render error recovery remain separate work.

The runtime error-lifecycle slice merged in
[PR #57](https://github.com/lmrrcc/jx/pull/57) as `6ebfc76`: the final integrated
bench passed 887 checks with 169 skipped, its reporting mutant was killed after
a passing baseline, and the 15-step local gate plus both Verify checks passed.
This qualifies the explicit runtime contract, not the remaining class options.

## Hook behavior

| API | Contract and current evidence |
| --- | --- |
| `useState` / `useStateLazy` | Snapshot values, pure queued functional updates, callable values stored without invocation; two instances, three queued increments, old handler snapshots, and remount reset are browser-tested. |
| `useReducer` | React's reducer scheduling with stable Java dispatch; batched actions are browser-tested. Reducers must be pure. |
| `useEffect` | After-commit setup, cleanup before changed-dependency setup and on unmount; development repeated setup/cleanup is browser-tested. |
| `useLayoutEffect` | React layout effect; DOM-ref focus on commit is browser-tested. |
| `useRef` / `useDomRef` | Stable mutable Java cell / nullable borrowed DOM handle; writes do not schedule a render. DOM attachment is cleared on unmount. |
| `createContext` / `useContext` | Scoped providers; native React provider adapters preserve scalar value comparisons and opaque object identity. Nested scope and unchanged out-of-cache integers are browser-tested. |
| `useMemo` / `useCallback` | React memo cache and dependency comparison. Callback identity across renders is browser-tested; calculations must remain pure and cannot rely on memoization for correctness. |
| `useSyncExternalStore` | React subscribes to an external owner; unchanged snapshots must retain identity. MVU and history stores are browser-tested consumers. |
| `useId` | Delegates to React; label/input linkage is browser-tested. SSR and hydration are not implemented. |
| Custom hooks | Ordinary unconditional Java methods composed from these hooks. |

`State.value()` is the value for that render. `set` schedules a replacement and
`update` queues a pure unary operator; neither mutates an already-captured snapshot.
The state setter and reducer dispatcher remain stable for a mounted hook slot.
React may evaluate initializers, updaters, reducers, and memo calculations again in
development. Effects and command interpreters own I/O.

Dependencies are explicit: `Dependencies.always()` omits the array,
`Dependencies.none()` supplies an empty array, and `Dependencies.of(...)` supplies
values. Use the same dependency-list length and order between renders.

## Promise observer isolation

`Promise.whenSettled` observers run asynchronously in registration order on the
browser thread. Each observer has its own microtask. If an observer throws, its
exception remains visible to the browser host; it neither changes the promise's
settled value nor prevents later observers from receiving settlement. Use `map`,
`flatMap` or `recover` when a callback's result or failure belongs to a derived
promise. Repeated settlement remains a no-op.

This matters when an application observer precedes the React bridge's subscriber.
The bridge caches one native thenable per Java `Promise`, so skipping its observer
can leave a `Hooks.use` reader permanently suspended even after the Java promise
has resolved. The compiling
[`PromiseObserverFixture`](../tests/runtime-browser/src/main/java/jx/fixture/PromiseObserverFixture.java)
owns the promise above Suspense and is mounted only at
`/?fixture=promise-observer`. Its first observer intentionally throws. The browser
test requires exactly one reported error, automatic removal of the fallback
before any parent update, and successful reuse of the same promise after rerender
and repeated settlement. It does not suppress browser or console errors.

R-27-03-PROMISE local evidence, 24 November 2026: before the repair, one of the
nine Promise JVM tests failed because the bridge observer remained pending; the
Chrome regression also failed because the reader remained on its fallback.
After the repair, all nine Promise tests pass. The runtime package passes 36 JVM
tests (29 core, including those nine, and seven Elm tests), the focused browser
regression passes, and the complete runtime suite passes 13 Chrome checks.
The task is in review: the full local push gate and CI Verify are pending.
These checks add no differential feature-pair credit and do not qualify all
asynchronous ownership, cancellation or cross-browser behavior.

Reproduce the focused checks after building the runtime as described below:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl jx-core -Dtest=PromiseTest test
npx playwright test -c tests/runtime-browser/playwright.config.js -g 'throwing Java Promise observer'
```

## Representation rules

| Java value/boundary | Representation |
| --- | --- |
| State, reducer values, props, store snapshots | Opaque Java values. The bridge recovers the same Java value through a scalar JSO accessor, not an `Object[]` return conversion. |
| String, Character, Boolean dependency or comparison value | Native JavaScript string/boolean, compared using `Object.is`. |
| Byte, Short, Integer, Float, Double dependency/comparison value | Native JavaScript Number. `NaN` and signed zero use `Object.is`; Java wrapper class distinctions are intentionally not retained in comparisons. |
| Long dependency/comparison value | Number only in the exact integer range ±9,007,199,254,740,991; outside that range fails explicitly. Use an explicit String binding for larger IDs. |
| Other Java objects, records, collections, callbacks | Opaque identity. `equals()` does not replace React identity. Records with equal fields are still different dependencies when newly allocated. |
| Context provider values | A React-owned adapter memoizes the original Java value using the normalized comparison value. Equal scalars retain their existing opaque value; ordinary objects compare by identity. |
| Foreign JavaScript props | An explicit typed binding encodes/decodes its known schema. There is no blanket reflection, bean conversion, or automatic JSON transport. |

Numeric normalization applies at state/reducer equality checks, context providers,
and dependencies. JSON codecs separately validate their wire schema. Long support
in Java computation does not imply exact native JavaScript Number interoperability.
Mutable values are not tracked: mutating a Java object in place does not create a
new snapshot or dependency identity.

### Signed-zero boundary regression

The native comparison path must retain JavaScript scalars all the way to React.
Returning a native number as Java `Object` passes it through TeaVM 0.16.0's
`JSWrapper` numeric cache. Its `Map` uses SameValueZero and can merge `+0` and
`-0` before React's `Object.is` comparison runs. A Java `JSObject[]` also boxes
elements when they enter Java array storage, so merely changing the element type
does not fix dependency comparisons.

The bridge now uses the public TeaVM JSO scalar types, `JSObject` receiver
signatures and a native JavaScript dependency array. Opaque Java values remain
opaque; the existing exact-range Long policy and numeric normalization do not
change. A deferred `useDebugValue` formatter captures its original Java argument,
so it does not reconstruct a typed value from the normalized native scalar.

The compiling [`ScalarBoundaryFixture`](../tests/runtime-browser/src/main/java/jx/fixture/ScalarBoundaryFixture.java)
is isolated at `/?fixture=scalar-boundary`, outside the default hot-reload tree.
Its three browser regressions independently check numeric state, dependency
consumers and context. Boolean updates force dependency/provider rendering, so
a broken numeric state bailout cannot hide those other defects. The tests cover
both signed-zero directions, unchanged-sign state bailout, stable dependencies
on an unrelated render, memo/callback, insertion/layout/passive effects,
imperative handles and a memoized context consumer. Unexpected console or page
errors fail the tests.

Local reproduction on 25 November 2026: the first version of all three tests
failed before the repair and passed after it in the implementation worktree.
The standalone prerequisite then passed its runtime package (29 core and seven
Elm JVM tests) and the complete 16-test Chrome runtime suite. That final run also
includes the strengthened checks for unchanged-sign commit bailout and passive
effects after an unrelated render, alongside Promise and hot-reload regressions.
Generated JavaScript was checked for direct numeric values, native array slots
and `Object.is` without the numeric wrapper round trip. The local push gate and
Verify remain pending. These checks add no React feature-pair credit.
Cross-browser behavior, changing numeric wrapper classes in a hook slot and
DevTools formatter invocation have no new qualification from this regression.

After building the runtime, the focused check is:

```sh
RUNTIME_PORT=4579 npx playwright test -c tests/runtime-browser/playwright.config.js tests/runtime-browser/tests/scalar-boundary.spec.js
```

`RUNTIME_PORT` defaults to 4373; it changes both the fixture server and browser
test URL for isolated verification.

## DOM and interop

`Views` supports native elements, fragments, components, keys, iterable children,
conditional children, scalar text, and context providers. Null and boolean children
are absent. Strings remain escaped text. `Attributes` separates event callbacks
from scalar props, normalizes `class`/`for`, and rejects string event handlers,
raw HTML that is not an explicit `RawHtml` value, reserved prototype assignment, and executable `javascript:` URLs. `Style`
holds explicit CSS property values. `DomRef` exposes focus and value without
leaking a server dependency into the core.

`React.boundary(child, fallback)` is an actual React class error boundary. The
bridge unwraps Java render exceptions through TeaVM's exception interoperability.
React error boundaries do not catch event callbacks or unrelated asynchronous
work. `React.guarded(handler, failure)` provides explicit event failure routing;
HTTP failures are typed results.

`React.binding(name, nativeComponent, propsEncoder)` returns a typed Java component
for a JavaScript React component. `React.exportComponent(component, propsDecoder)`
returns a native function to install once in an ordinary React application. The
runtime fixture exercises both directions with stateful components. This proves
the bridge shape, not compatibility with every third-party component library.
Bindings for refs, complex values, and individual library contracts still require
their own tests.

## Children traversal, composed keys and native nodes

R-27-02a, 24 November 2026, merged in [PR #39](https://github.com/lmrrcc/jx/pull/39). The contracts below pass JVM, full
browser-matrix and runtime hot-replacement checks; all three scoped mutants were
killed and Verify passed. See the [interaction evidence](ga-react-interactions.md#r-27-02a-children-contracts)
for the reproduction and current limits.

`Views.childrenValue` represents a component's implicit `children` prop. No
children or a single null produces null; one child stays that child; multiple
authored siblings become `View.Items`. A supplied array or iterable stays a
collection even if it contains one item. The compiler uses this contract in both
generated Java and editor projections. An authored `<>...</>` remains an explicit
`View.Fragment`: `Children` treats it as one opaque element, including an empty
fragment, and never traverses its contents.

`Children.count`, `forEach`, `map` and `toList` traverse nested collections.
Null/boolean positions inside a collection count as empty positions; flattened
output omits empty entries. `Children.only` accepts one valid element, returning
that element unchanged. A singleton collection, text, null or a portal is not an
element and is rejected. `View.ElementExtension` distinguishes native React
elements from opaque nodes: a `React.strictMode` element passes `isValidElement`
and `only`, while a `React.portal` node fails both element checks but counts as
one traversed child.

Mapping composes source keys, nesting paths and returned-element keys, preserving
local key namespaces when arrays are flattened. `View.Keyed` carries replacement
identity metadata without adding a React wrapper or fragment; the renderer must
keep the underlying type, props, refs and children. `Views.key` exposes that
effective key. Mapping does not mutate the source views. Fixed authored siblings
retain `View.Items.staticChildren` validation metadata, avoiding false missing-key
warnings for fixed positions. Dynamic collections and mapped output retain normal
React list-key validation; the flag does not change reconciliation identity.

Numeric keys use native JavaScript scalar spelling, not Java's default number
formatting. The JVM and TeaVM consumer vectors cover signed zero, the plain and
exponential notation boundaries, subnormal/minimum and maximum doubles, a widened
float, `NaN`, infinities and the largest exact JavaScript integer. Explicit strings
also exercise React's `:`/`=` key escaping. A long outside the exact integer range
is rejected; use a string for such an identifier. Keys remain metadata, never
component props or DOM attributes.

The compiling Java consumers are
[`CombinedChildrenContract.jx`](../tests/conformance/src/main/jx/jx/conformance/cases/CombinedChildrenContract.jx),
[`CombinedChildrenMap.jx`](../tests/conformance/src/main/jx/jx/conformance/cases/CombinedChildrenMap.jx)
and [`CombinedChildrenList.jx`](../tests/conformance/src/main/jx/jx/conformance/cases/CombinedChildrenList.jx).
The contract fixture creates its unmounted portal only after a button event,
keeping initial server rendering browser-independent. API Javadocs live beside
[`Children`](../jx-core/src/main/java/jx/Children.java),
[`Views`](../jx-core/src/main/java/jx/Views.java) and
[`View`](../jx-core/src/main/java/jx/View.java).

A separate regression exposed mapped native wrappers assigning hot-reload
checkpoint paths by position instead of their composed keys. The repair now uses
the composed identity in those paths. The runtime suite passes all 12 checks,
including hot replacement of mapped DOM and `StrictMode` wrappers; this is distinct
evidence from ordinary state retention during React reconciliation. It does not
qualify opaque foreign bindings or error-boundary fallback ownership: a fallback
callback runs outside the original Java render frame, whose owner is not restored
by this change. Those lifecycle combinations remain open in R-27.

## Elm Model–View–Update

`Program<Model, Message>` supplies pure `init`, `update`, `view`, and subscription
descriptions. `Transition` contains an immutable model and command descriptions.
`Store` serializes dispatch, commits the model, notifies observers, reconciles
subscriptions, and then starts commands. Reentrant command replies are queued;
commands never execute inside an update or React rendering.

Commands have keys and one accepted result. Replacement cancels the prior command
and invalidates late replies even when the transport ignores cancellation.
Subscriptions retain their resource while their key remains present; include
configuration in the key. Removing the key cancels the source. Cancellation must
be idempotent and nonthrowing. Operational failures should become typed messages;
unexpected interpreter/update failures propagate and stop the store's owned work.

`Programs.useProgram` constructs a store without starting effects, observes it
through `useSyncExternalStore`, and starts/stops it in a React effect. Stop preserves
the model; restart reinterprets initialization commands and current subscriptions.
Strict Mode may therefore start/cancel/start an operation. This is not exactly-once
I/O: server operations need their own idempotency strategy when required.

The default bound is 1,024 listeners, queued messages, active commands,
subscriptions, and synchronous messages per drain; constructors allow a smaller
or larger positive bound. A stopped store rejects direct dispatch; stale owned
callbacks are ignored. Store snapshots must be immutable and keep identity while
unchanged. Do not duplicate the same model into independent hook state.

## Evidence and limits

The compiling consumer is
[`RuntimeApplication.java`](../tests/runtime-browser/src/main/java/jx/fixture/RuntimeApplication.java).
Run:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/runtime-browser -am package
npm run build:runtime
npm run test:runtime
```

The Playwright suite uses actual Chrome, React and TeaVM output, including disabled
networking after initial asset load. The MVU module also runs focused JVM tests for
commit ordering, reentrancy, stale replies, cancellation, restart, failure, and bounds.
These validate records, sealed message hierarchies, lambdas, collections, ordinary
Java exceptions, and the Java APIs reached by the fixture. They do not establish
support for the full Java 25 standard library. Server Spring, filesystem, JDBC,
blocking network calls, and thread-based application workflows are outside this
browser subset. TeaVM reachability diagnostics remain part of the build.

## State-preserving development replacement

The development loader keeps the running application available during a rebuild.
After loading a successful candidate, it captures the latest **committed** state,
disposes the previous React roots and owned work, and starts the new compiled Java
runtime with portable checkpoints. This replaces React roots without reloading
the document. It does not pass Java instances between independently compiled TeaVM
bundles: their class identities and representations can differ.

The compiler supplies `ComponentType(name, stateSignature, render)` metadata. Logical
component paths include their parent/container position and explicit list keys.
Unchanged component fingerprints preserve compatible state slots. A changed or
missing fingerprint resets that component's state. The two-argument descriptor
constructor remains valid but intentionally has no hot-restoration guarantee.
Compiler fingerprints are conservative for hook order, state types, and custom
hooks; unknown behavior must reset rather than guess.

Scalar `useState` and `useReducer` values infer codecs from their initial String,
Character, Boolean, or numeric wrapper type. These codecs retain exact Java values,
including Unicode strings, null after initialization, integer limits, signed zero,
and NaN. An initially null value has no inferable type: supply an explicit codec,
for example `Hooks.useState(null, StateCodecs.strings())`. Callable values, arbitrary
objects, resources, and identity-sensitive values are not automatically serialized.

Custom records/collections require a pure `StateCodec<T>` with a stable schema id,
string encoder, and validating decoder:

```java
State<Model> model = Hooks.useState(initialModel, MODEL_CODEC);
// MODEL_CODEC.decode reconstructs Model and its immutable collections in the new runtime.
```

Change the codec's schema when its representation becomes incompatible. A different
schema or rejected payload resets the corresponding slot. Encoding failure resets
the containing component; unsupported values reset with a development notice.
No checkpoint payload is logged. This mechanism does not preserve arbitrary object
identity or claim transparent migration of every Java class.

For a separately owned MVU store, register it before mounting:

```java
Store<Model, Message> store = new Store<>(program);
HotReload.trackStore("application-model", "workflow-v1", store, MODEL_CODEC);
React.mountStrict("root", APP, new App.Props(store));
```

`Store` implements `StateTransfer`: restoration is allowed only before its first
activation, suppresses initial commands, and starts current subscriptions normally.
Old commands/subscriptions are cancelled during disposal. Pending operations are
not checkpointed or replayed. The model codec must normalize transient loading or
saving states when their work cannot resume, and expose a deliberate recovery path.
Strict Mode restarts do not replay initialization commands in a restored store.

Effects, refs, memo caches, context instances, DOM handles, and foreign JavaScript
component state restart. The development client restores input focus/selection
after the new root commits; state ownership remains in hooks or the tracked store.
Moving/removing components, changing keys, or changing incompatible hook metadata
can reset state. This is a development migration profile, not React Fast Refresh's
arbitrary JavaScript object-identity model.

The runtime contract is enabled only when the loader sets
`globalThis.__JX_HOT__ = {enabled: true}` before bootstrap. It exposes `capture()`,
`dispose()`, `restore(checkpoint)`, and `ready()`. Checkpoints contain JSON data and
encoded strings only; `ready()` waits for root commit and two animation frames and
rejects on an uncaught root-render error. Handled error boundaries retain their
normal application behavior. Development bundles share one React/React DOM vendor
runtime across generations, avoiding repeated delegated DOM listener registration.
The compiled runtime exports `jx.react.HotRuntime` as `JxHotRuntime`. The generated
bootstrap reads its single `protocolN` method name before calling `main`; it does
not invoke the export, because TeaVM's exported wrappers can initialize the
application entry class. This probe does not initialize React, hot state or the application.
The plugin does not stamp its own version onto an arbitrary compiled bundle.
Missing runtime exports fail bundling before new assets are published, and a
protocol mismatch requires a fresh development page before teardown. Production
bootstrap does not require this export or enable hot replacement. See the
[runtime migration](maven.md#development-runtime-attestation).
The loader must capture before disposal, retain the checkpoint if candidate startup
fails, and leave the old tree running on build/load failure. Runtime bounds cover
4,096 component instances, 256 hooks per component, 128 tracked stores, 1,048,576
UTF-16 code units per encoded state value, and eight MiB per whole checkpoint.
Capture and restore validate the same complete JSON envelope before changing
incoming checkpoints or readiness. Functional paths are unique and bounded to
32,768 UTF-16 code units; hook kinds to 64 and schemas/store identifiers to 1,024.
Unsupported hook slots retain their empty-schema/null-payload representation;
an empty string remains valid encoded state. Capture rejects invalid structure
before teardown, leaving the old application available. This structural check
does not preflight future codecs or sandbox JavaScript getters and `toJSON`.
See the [functional validation evidence](evidence/functional-checkpoint-validation.md).

The browser suite's `HotApplication` fixture loads separate TeaVM module generations
and checks scalar/keyed state, a controlled String form, reducers, a record containing
an immutable list, and an Elm store. It verifies new-runtime class identity and
working post-replacement handlers, lifecycle cleanup, suppressed initialization,
and safe resets after fingerprint/schema changes. The dev workflow additionally
needs source-edit/build tests; a successful checkpoint transfer alone does not
prove watcher/editor integration.

As of 23 November 2026, portals, transitions/deferred values, Suspense, promise-based
lazy component factories and component refs are implemented with differential
browser cases in the [feature register](evidence/conformance.tsv). `ComponentType.lazy`
defers its factory; it does not yet split the application into separately fetched
TeaVM modules. Root options, JX SSR/static rendering, hydration, resume, the RSC
protocol and `.jx` debugger stepping remain planned. The register records narrower
API options as well; a passing client case does not qualify server or other-browser
behavior. See the [dated progress review](status.md#progress-review--23-november-2026).

Source maps are generated for the TeaVM output; compiler/editor source mapping is
a separate contract. No payload-size or speed claim is made from the development
fixture's unminified bundle.

The opt-in [class commit journal](evidence/class-checkpoint-journal.md) remains a
partial R-28-04 foundation. Its class owner receives the registered JX root token
through a private React context. A portal keeps its logical owner even outside
the root's DOM container. A class rendered through an exported component in a
separate native React root may run normally, but disqualifies capture before
teardown; a matching path or the existence of another JX root is insufficient.
Only committed encoded strings transfer, with conservative rejection for the
unproved lifecycle cases documented in the evidence report.

The bounded [owner-attempt extension](evidence/class-skipped-checkpoint.md) also
handles a connected class receiving a props-only update whose explicit
`shouldComponentUpdate` returns false. The owner commit carries an exact attempt
token through React's ref/default-props copies. With no pending native updates,
it encodes that attempt's captured state and retires only that candidate. It
does not read live state from an ancestor commit, force a render or clear other
abandoned work. A native control and 34 runtime Chrome checks pass locally on
`4bd62af`; hidden own updates, Pure checkpoints, nullable/sparse codecs and
complete incoming/discarded ownership remain unqualified. Its scoped mutation,
integration gate and Verify are still pending.

Explicit [nullable and sparse class codecs](evidence/class-checkpoint-presence.md)
are qualified locally on `6dd30ab` with the strengthened consumer `1e589e7`.
`withNullableState` permits a decoded null
aggregate; every non-null result still passes the descriptor's exact state
schema. A declared `StateCodec<S>` must distinguish absence, own undefined,
explicit null and values itself; no serializer or default value is inferred.
The complete 39-case runtime suite passes in two disjoint Chrome groups, with
independent TeaVM generations and post-restore edits. Pure and hidden own-update
checkpoint behavior remains unqualified. The current loader calls a candidate
decoder after disposing the old root: exceptions or invalid returned state fail
readiness, and a corrected generation can recover the retained checkpoint.
Typed candidate decoder validation before teardown is separate planned work.
The candidate constructors start with a deliberately different value, so restored
null is distinguished from resetting to a constructor default.

The [Pure checkpoint extension](evidence/pure-class-checkpoint.md) preserves
React's own shallow comparison on `d2bc44c`. Default Pure classes receive stable
framework props and no artificial should-update policy. An unchanged-fields
bailout keeps the same checkpoint under the required immutable state/codec
contract. Explicit custom policies retain the exact-owner path and React's own
warning. Five focused native-control cases and the preceding 39 runtime cases pass
on Chrome, including queued callbacks, context, derivation, independent-generation
restoration and external-root rejection. Hidden updates and unmatched discarded
attempts remain conservatively rejected. Mutation, full integration and release
verification are pending; candidate decoder preflight is still separate.

A [native hidden-commit investigation](evidence/hidden-class-commit-signals.md)
passes three focused Chrome controls. A suspended class can expose speculative
state 99 while its retained descendant commits DOM state 2; both enclosing
Profilers then fire and observe 99. Hidden skipped own updates provide neither
an owner insertion effect nor a class commit callback. These probes establish
why subtree profiling and live state sampling cannot qualify those checkpoints;
hidden support remains open and capture still rejects unproved updates.

The explicit [candidate preflight slice](evidence/class-checkpoint-preflight.md)
validates captured class state in the new generation before the actual development
loader disposes the old root. `ClassCheckpointRegistry` selects a declared
descriptor by checkpoint signature/schema, decodes and validates its exact state
contract without constructing a peer. An exported `JxClassCheckpoints.validate`
uses `ClassCheckpointPreflight`; the application provides a neutral TeaVM entry
class so export calls do not initialize its startup class. Missing or rejecting
registries leave the old DOM and event handlers live, and a corrected generation
captures their latest state. This explicit setup has local JVM, ESM and actual
Maven-bootstrap evidence on `a3c1539`; the subsequent
[protocol-4 integration](evidence/class-checkpoint-hot-integration.md) passed 208 JVM,
71 runtime and five actual Maven-bootstrap checks. Automatic compiler discovery,
mutation/integration gate and publication remain pending.
It does not sandbox arbitrary application initializers or qualify hidden commits.

The [functional boundary ownership correction](evidence/hot-boundary-ownership.md)
uses protocol 5. Fallback conversion inherits its exact receiving position and
public root context. Functional instance registration survives Activity disconnection
until actual unmount; capture rejects external or disconnected owners and duplicate
paths instead of losing one owner's state. The isolated slice passes 126 JVM and all
75 runtime checks, including two independent boundary counters restored through a
new TeaVM generation and portal placement. Frameless exported-wrapper hook
preservation remains separate; this does not infer root ownership from DOM paths.

## Runtime metadata and test scopes

The R-29 APIs below have compiling consumers and differential evidence:
14 focused checks pass, with 18 inapplicable cells, on 25 November 2026. The
integrated full bench passes 847 checks with 169 inapplicable cells across 127
cases, on merged class-authoring base `3e1db97` (code `52eb29e`). Client 125 reference /
124 JX, hydrate 94, static 100 and lazy 105 per side pass. All four scoped utility
mutants were killed after the unmutated baseline passed, with zero survivors or
unusable mutants. PR #52 merged as `8fdbed0` after the 15-step local gate and both
Verify checks passed on `f0b5a5b`;
these results do not qualify every diagnostic depth, synchronous test API or
browser engine.

`React.version()`, `React.domVersion()` and `React.clientVersion()` read the loaded
browser runtime exports. `ReactServer.version()` and `ReactStatic.version()` read
the corresponding server entry points. They do not duplicate pinned version text
in the Java framework. `ReactDiagnostics.captureOwnerStack()` returns React's
development owner stack, or null when it is unavailable, including production
builds. An empty string is a valid distinct result. React's bounded ten-frame
element creation stack can truncate deep TeaVM conversion chains, so an active
Java component may have no printable owner frames. The raw result is preserved;
full Java owner-chain diagnostics remains an R-29-04/R-31 gap. This diagnostic
text is not a stable application protocol or a Java stack.

`React.unstableBatchedUpdates(() -> result)` delegates to React DOM's legacy
export, retaining the callback's Java result and propagating failures. Modern
roots already batch automatically; this API does not promise immediate DOM reads.

`ReactTesting.act(() -> promise)` is an asynchronous test scope. Await its result
before checking rendered output or starting another scope. It resolves after
React flushes scheduled updates/effects and retains the Java callback result;
callback and flush failures reject it. Nested scopes must also be awaited. There
is no cancellation or support for overlapping independent scopes. Production
React does not implement `act`, so the returned promise rejects.
The JavaScript test host owns `globalThis.IS_REACT_ACT_ENVIRONMENT = true` and its
restoration; the library never changes that global setting.

`ReactTesting.act(Runnable)` supplies a synchronous callback to native React.
Synchronous work can flush before the call returns; always await its delivery
promise as well, because suspending or asynchronous work is not guaranteed to
finish synchronously. Prefer the supplier-of-promise overload for new tests:
[React recommends awaited asynchronous scopes and plans to remove synchronous
scopes](https://react.dev/reference/react/act). The runnable runs once, returns no
value, and preserves an original Java failure. Production rejection happens
before invoking it. The consumer checks the DOM and effect log immediately after
the method returns, before any host await can hide delayed flushing, and again
after completion. Its failure and production cases also run against native React.

Pre-GA source compatibility: adding a functional-interface overload may change
overload selection for untyped statement-expression or throwing lambdas and
`act(null)`. Type the callback as `Runnable` for a synchronous scope or
`Supplier<Promise<T>>` for an asynchronous scope. Existing typed method descriptors
remain available; no asynchronous scope is converted to a synchronous one.

The compiling consumer in `tests/conformance/src/main/java/jx/conformance/UtilitiesExports.java`
mounts and disposes a root with `act`, releases an asynchronous gate, verifies an
effect that schedules another state change, and exercises rejected and nested
scopes. `ReactTesting` is intended for development tests, not application handlers.

## Typed Server Functions

`WireCodec<T>`, `ServerFunction<I,O>` and `ServerFormAction<S>` are explicit
portable contracts. Framework adapters bind native Flight references through
`ReactServerFunctions`; ordinary Java application code calls the typed handle or
passes its server form action to `Hooks.useActionState`. The server receives a
fresh verified invocation context and validates all client-owned inputs. A function
ID, previous UI state or hidden field never establishes authorization.

This first protocol carries bounded codec strings and native text FormData through
actual React Server Functions. It does not claim general Flight serialization,
production authentication, HTTP uploads or G0 Spring integration. See the [consumer, boundaries and evidence](evidence/server-functions.md)
and the [implementation plan](evidence/server-functions-plan.md).

The subsequent [postback boundary](evidence/server-form-postback.md) carries the
native Server Function unchanged through `useActionState(action, initial, permalink)`
and passes React's formState to matching SSR/hydration. It can submit through a
native POST before hydration. A client callback instead uses
`useActionStateAsync(action::call, initial)`; React can queue its form events while
hydration is suspended, then invoke the server with captured FormData and the
preceding result. The [replay consumer](evidence/server-form-progressive-replay.md)
proves that distinct path. A client callback does not inherit the native server
function's no-JavaScript POST/permalink metadata.

## Typed Promise client props

`NativeClientPropsContract.PromiseSlot<P,T>` declares a non-null `Promise<T>`
and a pure `WireCodec<T>` for its result in the shared contract JAR. The generated
client binding passes a native Flight promise; the receiving `.jx` component can
read the stable Java promise with `Hooks.use` inside Suspense. Result encoding
and decoding run after settlement, with a 65,536 UTF-16 code-unit bound and an
explicit codec representation for null. Exact slot/native-promise identity is
preserved across receiving renders within the current TeaVM generation.

This handle neither cancels its producer nor belongs in a hot checkpoint.
The public promise boundary accepts native Flight promises with a data-method
`then`, not arbitrary accessor-based thenables. See the compiling
[`DeferredProps`](../tests/rsc-proof/contract/src/main/java/jx/fixture/rsc/DeferredProps.java),
[`DeferredMessage.jx`](../tests/rsc-proof/client/src/main/jx/jx/fixture/rsc/client/DeferredMessage.jx)
and [local qualification/remaining limits](evidence/flight-promise-props.md).

## Typed File client props

`NativeClientPropsContract.FileSlot<P>` declares a non-null `FormData.File` and
an exact byte ceiling in `0..8 MiB`. Native Flight transports the bytes as a Blob;
the slot additionally carries the filename and last-modified timestamp. It checks
the declared size before sending and before receiving adaptation, rejects
accessors and malformed metadata, and retains the receiving handle's identity
for the same immutable wire envelope. `readBytes(limit)` returns independent
owned byte arrays. Receiving checks happen after Flight's Blob allocation and
do not replace a host transport budget.

The sender accepts framework native handles from `Forms`, explicit
`React.file(JSObject)` interop, or the Java-only
`React.file(byte[], name, type, lastModified)` factory. The latter immediately
copies bytes and keeps native filename/MIME normalization; exact signed
timestamps are checked before native conversion. See its
[compiling consumer and evidence](evidence/java-file-factory.md).
Names are untrusted text, and a MIME label does not validate content.
See the shared [`FileProps`](../tests/rsc-proof/contract/src/main/java/jx/fixture/rsc/FileProps.java)
and [qualification status and limits](evidence/flight-file-props.md). This File
handle is not portable hot-checkpoint data or an upload authorization contract.

## Exact Date client props

`NativeClientPropsContract.DateSlot<P>` carries a non-null Java `Instant` as a
native Flight Date. Values must have exact millisecond precision and remain in
the native Date range, ±8,640,000,000,000,000 epoch milliseconds. Submillisecond
precision and overflow fail explicitly. Native brand/validity and slot metadata
are checked before the data codec; adaptation retains the Java instance for the
same unchanged native Date and rejects mutation of an adapted payload.

This immutable value contract does not expose Date setters or promise distinct
Java identities for equal-valued native Date instances. That identity/mutability
surface remains an open R-30 option. See the
[shared contract, compiling consumer and qualification](evidence/flight-date-props.md).

`DateHandleSlot<P>` and `DateValue` supply the separate identity-bearing contract.
Create a native identity with `React.date(Instant)` or `React.invalidDate()`, or
adapt a genuine native Date through `React.date(JSObject)`. `instant()` returns an
immutable `Optional<Instant>` snapshot; empty means Invalid Date. `setInstant`
validates exact precision/range before mutation, and `invalidate()` explicitly
sets the native invalid value. These mutations do not schedule React renders and
must stay outside render. Native and Java aliases observe the same mutable Date.

The slot declares `{date: Date|null}` because pinned Flight loses Invalid Date to
null. The receiving native Date or invalid envelope determines handle identity;
no alias identity is invented across requests or generations. See the actual
[native oracle, consumer and local qualification](evidence/flight-date-handles.md).

## Owned temporary references

`ReactTemporaryReferences<T>` owns one browser-thread exchange outside rendering.
It retains exact non-null Java values behind opaque typed handles; only native
temporary placeholders cross Flight. Register values, encode once, and send the
body with the owner's correlation ID, schema and signal to a fixed permitted
host. Receive the native Response once and close on disposal. The native set is
private; another owner's handle or response fails. Results expose the original
Java identities only after the entire response reaches EOF.

Capacity is 1–32 values, deadline 1–10,000 ms and each payload at most 64 KiB.
Schema IDs match `[a-z][a-z0-9.-]{0,127}`. A decoded-root observer reports progress
without exposing values; its failure rejects and closes the exchange. Success,
failure and explicit close release ownership and stream readers. Correlation
does not authorize a server operation. The current
[Java consumer and native control](evidence/temporary-reference-design.md) use a
read-only proof host; authenticated Server Function integration remains open.

## Exact BigInt client props and scalar comparison

`NativeClientPropsContract.BigIntegerSlot<P>` transports a non-null Java
`BigInteger` through native Flight BigInt. Its declared magnitude limit is
1–4096 bits, admitting zero and both signs up to `2^maxBits - 1`. Neither direction
passes through JavaScript Number. Native type and magnitude are checked before
the shared data codec; decimal adaptation is canonical and bounded. Receiving
checks follow Flight parsing and do not replace a host's transport budget.

The React adapter now treats every BigInteger as a native BigInt scalar in hook
state and dependency comparisons, including values constructed locally. Equal
BigInteger values compare equal even when they are distinct Java instances;
BigInteger.ONE and Integer 1 remain distinct, matching native `1n` and `1`.
This is an explicit addition to the scalar contract. Hooks retain typed Java
snapshots; no global object interning or identity cache is used. See the
[shared JAR, Java consumer and differential evidence](evidence/flight-bigint-props.md).

## Native binary client props

`NativeClientPropsContract.BinarySlot<P>` declares one non-null `BinaryValue.Kind`
and a byte ceiling from zero through 8 MiB. The closed kind set covers ArrayBuffer,
DataView, Int8/Uint8/Uint8Clamped, Int16/Uint16, Int32/Uint32, Float32/Float64 and
BigInt64/BigUint64 arrays. `React.binary(kind,
byte[])` copies immediately into a native value; `React.binary(JSObject)` borrows
a genuine native value. The resulting `BinaryValue` retains native object identity,
offers bounded fresh byte-array copies and explicit unsigned byte access/mutation.
It exposes only its span, never the potentially pooled backing buffer. Retaining
a view can nevertheless retain that larger buffer. Handles remain local to one
JavaScript generation and are not checkpoint data.

The adapter checks native kind, backing validity and span limits before the shared
data codec. Detached buffers and resized out-of-bounds fixed views fail; a valid
empty view remains distinct from those errors. The current span is checked again
on every access. Native mutation belongs in handlers/effects and schedules no
React update. Receiving limits follow Flight allocation; they are neither a wire
budget nor a total retained-memory quota. See the
[Java consumer and differential evidence](evidence/flight-binary-values.md).

Typed-array factories require the byte-array length to be aligned to the declared
kind's element width before native allocation. Construction reinterprets copied
bytes directly, preserving floating-point and 64-bit integer bits without Number
conversion. DataView accepts arbitrary byte lengths. Public operations address
unsigned bytes within the span; typed element access, resizing, shared memory,
nullable slots and collection graphs remain separate work. See the
[additional kinds and actual Flight proof](evidence/flight-binary-kinds.md).
## ViewTransition options and browser animation handles

`React.viewTransition(ViewTransitions.Options, children)` adds typed class maps,
all four native callbacks, name identity tokens and refs. The original
`React.ViewTransitionOptions` constructor remains source-compatible. Callbacks receive
an immutable type list and return a nullable cleanup `Runnable`; React owns their
timing. Exceptions propagate to the same native promise/error reporting path.

The instance exposes typed handles for React's public pseudo-element operations.
The accompanying animation API covers a documented time-based WAAPI subset;
handles are generation-local, owned animations require cancellation, and no animation
is a hot checkpoint value. Object-name pseudo helpers have an observed limitation
in the pinned React runtime. See the [contract, real Java consumers and evidence](evidence/view-transition-options.md).
