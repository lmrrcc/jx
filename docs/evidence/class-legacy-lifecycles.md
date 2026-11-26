# Native legacy class lifecycles

R-28-03h2a, 25 November 2026. This is the explicit typed runtime slice for the
three deprecated lifecycle methods and their three `UNSAFE_` counterparts.
Package and focused differential tests pass. Combined source `cc929bb` passes
180 JVM, 1,041 full bench and 32 runtime checks. The unsafe-mount alias mutant
is killed after a passing baseline at `e296d4a`; the next-context mutant is
killed after a passing baseline at `4dcaf41`. Push gate and Verify are pending. Compiler declaration sugar is R-28-03h2b.
See [combined qualification](react-options-integration.md).

## Public contract

`ClassComponent` exposes `componentWillMount()`,
`componentWillReceiveProps(P)` and `componentWillUpdate(P,S)`, plus each
`UNSAFE_` spelling. Each is selected independently by its `Lifecycle` flag.
The native type installs only declared methods, and extends actual
`React.Component` or `React.PureComponent`. React decides when to invoke them;
JX does not simulate lifecycle ordering or suppress native warnings.

The context-aware policies are immutable descriptor modifiers:

```java
descriptor.withContextWillReceiveProps(theme, LegacyVariant.UNSAFE,
    (peer, nextProps, nextContext) -> { /* typed pending input */ });
descriptor.withContextWillUpdate(theme, LegacyVariant.DEPRECATED,
    (peer, nextProps, nextState, nextContext) -> { /* typed pending input */ });
```

The requested `Context<T>` must be the exact descriptor context. Null arguments
fail at construction; a different context fails explicitly. The pending context
value itself may be null. A policy replaces only its selected spelling, leaving
the other spelling and existing context/Pure/derivation/checkpoint settings intact.
The peer's current props, state and context are not overwritten before dispatch.
Pending values pass through the declared schemas; callback failures propagate.
No unchecked cast, dynamic property map or private React structure is involved.

These callbacks run during rendering. React may retry or abandon their work;
they must not acquire external resources or be treated as commit notifications.
Mount/receive callbacks can enqueue native state updates; will-update callbacks
must not call `setState`. Native derived-props or snapshot APIs suppress legacy
callbacks. A derived-error callback alone does not suppress them. Supported
deprecated behavior remains distinct from React 19's removed legacy context API.

## Evidence

The [Java consumer](../../tests/conformance/src/main/java/jx/conformance/cases/ClassLegacy.java),
[native React reference](../../tests/conformance/reference/cases/class-legacy.jsx)
and [shared spec](../../tests/conformance/specs/class-legacy.spec.js) exercise:

- `class-legacy`: deprecated then UNSAFE mount queues; pending versus current
  values; queued receive updates before Pure/SCU; skipped render with committed
  callbacks/current state; force updates; pending context bypass; retained DOM.
- `class-legacy-suppression`: derived props and snapshots each suppress all
  six callbacks while preserving committed lifecycle methods; derived errors
  alone leave legacy callbacks active. Exact expected development warnings remain
  observable, and any additional page/console error fails the browser case.
- `class-legacy-interrupted`: initially absent content mounts into Suspense,
  queues state and suspends. Abandoning it leaves the public ref detached and
  never commits its callbacks or unmount method, even after its gate resolves.
  A later keyed attempt commits its own fresh state and callbacks. Two bounded
  fixture-owned promises are settled by explicit events, without timing sleeps.
- `class-legacy-server`: actual Node `renderToString` processes both mount
  queues before HTML, preserves modern suppression, and invokes no committed
  lifecycle or update callbacks. Its three other modes are explicitly `n/a`;
  the browser cases separately cover hydration, static HTML and lazy mounting.

Three JVM tests check variant dispatch, metadata preservation, typed policy
precedence, schema/context guards, current-value retention and original exception
identity. They do not substitute for native scheduling tests.

The package passes **72 core / 11 React / 54 compiler / 15 Maven-plugin tests**
and compiles the actual TeaVM browser/server/lazy programs. The four new cases
pass **26 checks**, with **6 n/a** cells: three cases in all eight projects and
the server trace on both implementations. Static projects compare initial HTML
only. This is Chrome evidence, not browser-wide or IDE qualification.

Logs: `/private/tmp/jx-class-legacy-complete-build.log` (23.460 seconds) and
`/private/tmp/jx-class-legacy-complete-focused.log` (26.7 seconds). The first
package found a fixture call to a nonexistent React factory; it was corrected
to the existing `new Context<>(...)` API before qualification. No runtime
behavior or warning filter was changed to make the reference pass.

Two curated mutations are registered: `class-legacy-unsafe-mount-aliased` is
killed by all four legacy cases; `class-legacy-next-context-stale` is killed by
`class-legacy` in the second scoped campaign on combined production `cc929bb`.
They target native callback selection and the pending context passed to user
code. No new pair witness is claimed; the combined result table records all four cases.

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/conformance -am package
npm run build:bench
npm run build:bench-server
npm run build:bench-lazy
npm run build:bench-production
BENCH_PORT=59191 node_modules/.bin/playwright test -c tests/conformance/playwright.config.js -g 'class-legacy'
```

## Remaining scope

Automatic `.jx` declaration discovery, typed next-context overloads and original
source diagnostics are a separate compiler slice. The explicit Java consumer
does not establish native IDE completion, production-mode warnings, all possible
concurrent interruption sequences or checkpoint compatibility for these methods.
Default props and general sparse/nullable authoring have separate acceptance.
No supported class option is silently marked not applicable.

The public [React Component reference](https://react.dev/reference/react/Component)
describes the supported legacy methods and their caveats. The pinned React 19.3.1
client and server implementations determine the exact dual-spelling order,
modern-method suppression and pending context used in the differential fixtures.
