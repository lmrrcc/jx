# Typed Server Functions: client submission slice

Source `856a2c4`. R-30-04a implements a proposed explicit codec protocol, not the final generated G0
ABI. The actual React 19.3.1 Flight encoder/decoder and registered Server Functions
own references, transport values and the React action queue. Applications on both
sides of the Java consumer are Java; framework-owned JavaScript hosts the public
React transport. No client/server directive parser or custom renderer is added.

## Public contract

`WireCodec<T>` defines a stable schema identifier and pure, validated string
encoding/decoding. Each payload is at most 65,536 UTF-16 code units, independently
of HTTP byte limits. Null Java values are allowed only when their codec represents
them; the encoded string must be non-null. This is a serialization subset, not
automatic support for every React-serializable type.

`ServerFunction<I,O>.call(I)` invokes once and returns a typed Promise. A
`ServerFormAction<S>` retains a two-argument previous-state/FormData function.
Synchronous transport failures become rejected promises with the original Java
Throwable; transport-returned promises retain identity. There are no implicit
retries, second action queues or ambient authority in the function ID.

`ReactServerFunctions.bind` and `bindForm` accept references obtained through
React's native Flight decoder. `Hooks.useActionState(ServerFormAction<S>, initial)`
passes that exact native reference to React, encoding/decoding only state. It does
not copy private reference metadata or wrap away progressive-form information.
R-30-04a itself does not offer permalink or SSR postback. The subsequent
[R-30-04b slice](server-form-postback.md) now has local native-POST, HTML and
hydration evidence through additive APIs; integration qualification is pending.

Server `export`/`exportForm` require a host-supplied verified-context reader. It is
called for every invocation, before the codec and handler, and must fail closed.
The Java handler still authorizes the addressed resource against authoritative
server state. All previous state and FormData are client-controlled claims.
Handles belong to one Java runtime and cannot be checkpointed across generations.

## Exercised application and host

`NoteContracts` is compiled into the separate Java browser and server artifacts.
`NotesForm.jx` calls a typed preview function and submits a native server form
action. `NoteActions` enforces note owner/tenant, optimistic version and scoped
idempotency. Authoritative title/version/ownership come from its server store,
never from previous UI state. Reusing one operation ID for different commands is
rejected. Results and retained operation records are bounded to 128 entries;
production persistence and idempotency expiry policy are not implemented here.

The loopback proof uses server-issued test sessions for Alice and Bob, not a
production identity provider. Its test administration endpoints require an
explicit fixture key and are outside an application deployment contract. Session
records expire after ten minutes and are bounded to 64. The HTTP boundary checks
Host, same Origin, session-bound CSRF, exact action IDs, codec/build versions and
operation identifiers before decoding/invocation. No request chooses a module or
export. `decodeReply` receives an empty reference resolver because this slice
accepts only codec strings and text FormData; nested references and React's
`module#export` fallback cannot select code.

Input is bounded to 512 KiB, 16 transport fields, 65,536 code units per field,
256 decoded array entries, exact argument count, exactly two text application
fields, eight active requests and a ten-second deadline. Output is bounded to
1 MiB. Response close rejects the owned pre-mutation gate, aborts the Flight stream
and releases admission. A mutation that has already committed is not rolled back
by disconnect; replay must use the same idempotency key. React component unmount
does not promise automatic network cancellation in this slice.

The server is a real webpack Node target with bundled Flight and one external,
server-conditioned React dispatcher. The browser is a separate webpack target
using the official React Flight plugin. Both use actual production React bundles
for the redaction probe. Unexpected failures retain a bounded, server-only
original cause and expose only an opaque correlation digest. Schema/domain
validation results are explicit safe state, not fabricated success.

## Evidence and open work

Local qualification passed. Package passed 60 core tests (six new handle
contracts), two React options tests, 53 compiler tests and 15 plugin tests, plus
both compiled TeaVM entry points. Initial execution exposed a TeaVM limitation:
an `async function` inside an imported JSBody fell back to an unbound import.
The bridge now uses an ordinary function returning a native Promise; no package
or React runtime is patched. The focused production suite passed **12/12 checks**,
six each on ordinary React and Java/JX: real form queue/pending, stable decoded
state on rerender, escaped submitted markup, two interleaved users, malformed
codecs and denied authority/reference variants, idempotent replay/stale state,
request abort before mutation and retry, and actual production error redaction.
The server-only marker is positively present in the server artifact and absent
from Flight failures and all browser JS/maps/manifests. A development Node decoder
cannot consume the pinned production error rows; the test now explicitly uses the
same production variant as its real server and browser bundles.

The original RSC/cache/async-context suite also passed **28 Node +4 Chrome checks**.
Logs are `/private/tmp/jx-server-functions-build.log`,
`/private/tmp/jx-server-functions-all.log` and
`/private/tmp/jx-server-functions-rsc-regression.log`. Structural baseline,
agent setup and gate-list consistency are checked separately. `Verify` and the
local push gate now include `npm run test:server-functions`; neither complete gate
has been run for this branch. No full conformance or mutation result is claimed.

The [trust-boundary plan](server-functions-plan.md) and
[postback evidence](server-form-postback.md) describe the separate normal-React SSR
host, `decodeAction`/`decodeFormState`, exact form-state handoff to hydration,
permalink and JavaScript-disabled submissions. Broader wire
types, multipart files, generated declarations/manifests, build skew recovery,
streaming composition, application-server deployment and Spring authentication
remain open. This slice grants no new pair-coverage or G0-completion credit.

Primary contracts: [React Server Functions](https://react.dev/reference/rsc/server-functions),
[use server](https://react.dev/reference/rsc/use-server),
[useActionState](https://react.dev/reference/react/useActionState),
[hydrateRoot](https://react.dev/reference/react-dom/client/hydrateRoot).
The pinned `react-server-dom-webpack` implementation was read for the public
register/decode functions and the documented bundler boundary; no private React
field is read or modified by the Java binding.
