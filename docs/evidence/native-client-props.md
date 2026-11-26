# R-30-04c2b2: typed native client props

Source `657958f`, locally qualified on 26 November 2026, extends the shared data-props contract with declared native
children, Server Functions and form actions. It uses the same verified shared
JAR, generated Java companions and generated browser/SSR bootstrap as 04c2b1.
Integration, full conformance, mutations, push gate and Verify remain pending.
It does not close R-30, R-31 or G0.

## Application and protocol boundary

`NativeNotesProps` is an ordinary Java record in the contract JAR. Its
`NativeClientPropsContract<P,D>` separates a codec-owned data projection from
schema-owned `Child`, `FunctionSlot` and `FormSlot` fields. The immutable layout
has 1–32 uniquely named slots. A native handle must belong to the exact declared
contract; an equal-looking foreign contract is rejected. There is no reflection,
raw map or string serialization of functions/elements.

The server uses the generated companion to bind a client reference, then a real
`.jx` component passes server-authored markup, a nested interactive client Counter,
and typed preview/save handles. The receiving `.jx` component renders those
children and feeds the original form reference into `useActionState`. Both sides
compile the shared JAR independently. No application JavaScript codec or bootstrap
duplicates its fields; JavaScript in this proof is transport or explicit React
reference/interop code.

Only the data projection uses `WireCodec`: a non-null string bounded to 65,536
UTF-16 code units, with codec-defined Java null semantics. The native envelope
separately carries ID, complete schema version, data schema and ordered slot
metadata/values. Exact own data fields, layout, kinds and metadata are checked
before the data decoder or props adapter. Accessor envelope fields are rejected.
Changing a declared codec schema after registration fails explicitly.

The function bridge keeps a weak association from each Java handle to its
original native function. Rendering, encoding and decoding do not invoke a server
handler. Java wrapper identity across repeated reads is not promised; native
reference identity/metadata are preserved. These objects belong to one runtime
generation and are never portable checkpoints. Public metadata does not prove
authority: the existing host still admits only its exact server-function/form
allowlist and rejects a client ID as an action. Actual Flight rejects an ordinary
JavaScript callback supplied in place of a serializable server reference.

## Opaque children and suspension

React documents children as an [opaque data structure](https://react.dev/reference/react/Children).
Its [client/server boundary](https://react.dev/reference/rsc/use-client) permits
server-authored JSX as a client component prop. The receiving bridge preserves
that boundary: native objects are borrowed `View.Extension` nodes, not necessarily
valid elements or clonable `ElementExtension` values. Actual native elements retain
their element representation. No private React fields or lazy initializers are read.

The first development StrictMode run reproduced two JX hydration failures while
the matching React cases passed: Flight supplied a deferred native child that
`React.isValidElement` did not classify as an element. Eager `Children` traversal
would resolve it before an authored descendant Suspense boundary. The correction
leaves resolution and invalid-object errors to React at the actual rendered
position. A plain object therefore fails through React rendering, after props
decode; the bridge does not claim eager validation of arbitrary native nodes.

Direct arrays are copied and checked before decoding: at most 4,096 positions
including containers, 64 nesting levels and 1,048,576 UTF-16 text units across
direct child collections. Length is checked before enumerating oversized arrays;
a Proxy regression proves its index introspection never runs. Holes and accessor
entries are rejected. These are bounds on directly exposed collections, **not**
total React-tree or deferred-result bounds. Native element internals and deferred
objects remain opaque. Transport byte/deadline limits remain the host's job.

The authored `NativeChildBoundary.jx` proves a pending native child reaches its
local Suspense fallback while an outside sibling commits. Releasing the controlled
promise replaces only that fallback and preserves the real sibling DOM node.
The matching native React case uses the same scheduling gate. The Node stream
probe observes the outside sibling and fallback in the first shell, before release.

## Local qualification

The checks below are recorded after the final focused run, not inferred from
compilation. The complete conformance matrix and feature-pair ledger are unchanged.

| Boundary | Evidence |
| --- | --- |
| Maven reactor package, no install | 73 core, 2 React, 66 compiler, 26 plugin tests passed; both independent TeaVM entries built; 25.011 seconds |
| Shared contract | Seven new JVM tests cover layout ownership, exact slot identity, bounds, null semantics, schema drift and original failures |
| Generated consumer | Existing real-javac source-less producer JAR test now compiles generated bind/export factories for nested generic native props |
| Normal React Node | 12 tests pass: six existing data-props/bootstrap and six native-slot checks, including authored Suspense shell and original Java decoder Throwable |
| Native registry and Flight | Six production Node checks pass; real Java tree serializes and an ordinary callback fails through Flight |
| Production browser | 50 reference/JX Chrome checks pass in 14.7 seconds, including eight native-props/deferred-child checks; actual nested Flight/SSR/hydration DOM identity, interactive state, native preview/save, two-user isolation and prior postback/HTTP regressions |
| Actual development StrictMode | 14 reference/JX Chrome checks pass in 7.4 seconds; both previously failing JX hydration modes pass, setup/cleanup/setup is observed, and the authored deferred-child fallback retains its sibling DOM node |
| Existing RSC and Flight | 28 Node and four Chrome checks passed before the final deferred-child correction; these are prior regression evidence, not a second run against that correction |

The final package log is `/private/tmp/jx-client-native-props-deferred-build.log`.

The expanded browser suite initially exhausted the fixture's 64-session cap:
the privileged test reset retained all earlier test sessions until expiry. Reset
now retires preceding sessions only after verifying no request is active, retaining
the authenticated reset caller. The cap remains enforced. This is test-host
lifecycle cleanup, not production session management.

Reproduce from the repository root:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl tests/rsc-proof/client,tests/rsc-proof/server -am package
node --test --test-timeout=10000 \
  tests/rsc-proof/client-props.test.js tests/rsc-proof/native-client-props.test.js
npm run build:server-functions
NODE_ENV=production node --conditions=react-server --test --test-timeout=10000 \
  tests/rsc-proof/actions/reference-registry.test.js
ACTIONS_PORT=59185 node_modules/.bin/playwright test \
  -c tests/rsc-proof/actions/playwright.config.js --workers=1
ACTIONS_MODE=development npm run build:server-functions
ACTIONS_PORT=59185 ACTIONS_MODE=development node_modules/.bin/playwright test \
  -c tests/rsc-proof/actions/playwright.config.js -g StrictMode --workers=1
```

Run provenance/tamper tests sequentially with bundle/registry verification: the
existing compiled-entry tamper test temporarily changes owned build bytes and
restores them. A concurrent verifier correctly rejects those temporarily stale
bytes. The normal-React tests are wired into `npm run test:rsc`.

## Remaining qualification

The added `CLIENT_NATIVE` index kind verifies a two-parameter contract field;
legacy client/data-props kinds remain supported. Unknown kinds fail closed in old
readers. This proposed pinned protocol is not a rolling-deployment ABI.

The proof covers resolved Flight JSX, opaque deferred child placement, declared
function/form slots and actual development/production React. It does not provide
typed general Promise/File/temporary-reference props codecs, arbitrary object
graphs, child transformation over opaque deferred nodes, cancellation of arbitrary
suspended server trees, production streaming, cross-generation native identities,
Spring deployment/authentication or server-cache invalidation. The new notes route
does not itself claim no-JavaScript POST; existing postback regression covers that
separate protocol. Browser evidence is Chrome only.
