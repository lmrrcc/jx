# R30/R31 Server Functions and postback hydration plan

25 November 2026; read-only design against `/private/tmp/jx-server-import-map`
and installed React/React DOM/react-server-dom-webpack **19.3.1**. No runtime
evidence is claimed by this original plan. Subsequent execution evidence is in
[04a client submission](server-functions.md) and
[04b native postback/hydration](server-form-postback.md). Statements of missing
implementation below describe the audited baseline, not those later local slices.

## Observed prerequisites

The Flight proof currently has a server-conditioned Node process and a browser
decoder, serving GET Flight only. It has no mutation endpoint and no HTML SSR.
`ReactHooks.java:157` wraps each action in a fresh function. That cannot be reused
for a Server Function: React's registered reference must reach `useActionState`
unchanged, or progressive form metadata is lost. Do not copy private `$$` fields.

Public pinned transport exports:

- `server.node`: `registerServerReference`, `decodeReply`, `decodeAction`,
  `decodeFormState`, `renderToPipeableStream`.
- `client.browser`: `createFromFetch` with `callServer`, `encodeReply`.
- `client.node`: Flight decoding and registered references with native form
  encoding, for use in a **separate normal-React SSR host**, not react-server.

`decodeFormState(result, originalPostBody, manifest)` produces the submission state
that must be supplied to both HTML rendering and `hydrateRoot`. The server checks
action signature, bound-argument count and permalink/key, and emits matching form
markers consumed during hydration. Passing arbitrary Java state into RootOptions
does not implement this protocol. `onDefaultTransitionIndicator` is not read by the
pinned public root functions and is outside this work.

## Deliverable order

### R30-04a — typed invocation and client form action

Create immutable, JVM/browser-portable function contracts and `WireCodec<T>` with
schema, `encode(T): String`, and `decode(String): T`. Do not repurpose `StateCodec`,
whose contract is specifically development checkpoints. A bounded encoded string
inside the official Flight protocol is an honest first serialization subset; no
record instance, Java closure or untyped map crosses runtimes.

Offer a typed `ServerFunction<I,O>.call(I): Promise<O>` and a typed
`ServerFormAction<S>` for `(previousState, FormData) -> Promise<S>`. Bindings retain
the actual native reference in generation-local weak associations. Java handles
and codecs remain typed; core contains no JSObject, Spring or Node dependencies.
An additive `Hooks.useActionState(ServerFormAction<S>, initial, permalink?)` path
uses the original native function and encodes/decodes only state. The HookRuntime
addition should default to explicit unsupported for existing custom runtimes;
Forms continues to pass React's dispatch through unchanged. Permalink may remain
unoffered until04b proves its pre-hydration behavior.

The server artifact alone owns `Definition`, invocation handler and authorization
dependencies. The generated/explicit allowlist names only owned functions and
known build modules/exports. Browser `callServer` uses native `encodeReply` and a
POST; the server validates and decodes, invokes Java, then returns actual Flight.
Both ordinary React and Java must call through the same transport shape.

Consumer: shared `SaveNoteState`/command records + codecs, Java `NoteActions` with
an injected store, and `NotesForm.jx` using the typed server action. A separate
event button calls a typed function directly inside a transition. Client form
submissions preserve pending/result/queue behavior without navigation. This slice
does not claim no-JS forms, HTML hydration, all serializable React value types,
directive syntax or Spring integration.

### R30-04b — native POST/permalink/SSR/hydrate

Add a third Node host or worker using normal React + `client.node` and the actual
SSR client-module manifest. Do not load both React conditions into one dispatcher.
The existing webpack build needs a Node SSR target as well as the browser target.

For a browser-native POST, keep the original bounded multipart body for native
`decodeAction` and `decodeFormState`. Execute exactly once and render the same form
component/action/permalink at the destination URL. Produce one bounded Flight
envelope `{tree, formState}` and use its exact bytes for SSR decoding and browser
decoding; the first proof can buffer at a stated cap rather than falsely claim
streaming SSR/Flight composition. HTML bootstrap data must be safely escaped or
transported as encoded bytes, never raw concatenated submitted text.

Introduce a protocol-owned typed FormState handle, not a public Object bag.
Preserve it through additive StreamOptions/RootOptions construction, or a separate
hydration-options type. Only initial pipeable/readable HTML renderers and
hydrateRoot are proven to read it in the pin. Reject it on createRoot, static or
resume paths that do not consume it, rather than silently ignoring it.

Acceptance: real JS-disabled POST navigates to permalink and produces the result
in HTML; a second delayed-JS test releases hydration over that exact response and
keeps DOM identity/state with invocation count exactly one. Subsequent hydrated
submit does not navigate. A different form/action/permalink/signature must not
adopt the submitted state. Then cover two queued actions and failure/retry.

### R30-04c / R30-05 — authoring and broader protocol

Generated Java client/server declarations, metadata/manifests and typed bound
arguments follow the executable runtime. Broader Flight values, file submission,
production streaming, rolling-version behavior and Spring adapters remain explicit
slices. Do not mark full R30 or G0 complete from04a/b.

## Mandatory trust and lifetime boundaries

- Authenticate from verified server context, never submitted user/tenant fields.
  Authorize both the action and addressed resource inside the Java handler.
  Initial state, previous state, hidden inputs, action IDs and bound values are all
  client controlled. Recheck authoritative storage/version before mutation.
- Cookie-authenticated POST requires exact allowed Origin/Host and a session-bound
  CSRF token before decoding. The proof can use bounded server-issued test sessions;
  that is not evidence of production identity-provider or G0 Spring integration.
- A build-owned null-prototype manifest is necessary but insufficient by itself:
  pinned `resolveServerReference` supports `id#export` fallback. Generated modules
  must export only protected action wrappers; every wrapper checks the expected
  action in its verified request context. No request chooses an import path.
- Global registered functions must read request context **at invocation**, using
  host AsyncLocalStorage then explicit Java arguments. Never capture one request
  in a process-global reference. Bound arguments contain public untrusted data,
  never server credentials, services or closures.
- Bound request bytes, multipart parts/fields/files, argument arity, decoded state,
  codec depth, response bytes, active calls and deadline. `decodeReply` exposes
  `arraySizeLimit`; `decodeAction` does not in this pin (internal default1e6).
  External bounds plus worker/process isolation are needed if a hard decode
  CPU/memory budget is required. Reject unsupported wire types explicitly.
- Propagate disconnect/deadline to request-owned work; dispose listeners and
  decoder resources. Ending a response is not proof that a remote mutation rolled
  back. No automatic retry; use a session/action-scoped idempotency key and an
  authoritative version check where a command can be retried.
- Use actual production React packages to prove redaction. `onError` returning a
  digest in development alone does not remove debug metadata. Expected validation
  is typed safe data; unexpected errors expose only safe code/digest/correlation
  ID. Keep diagnostics server-side without tokens/body dumps. Scan Flight, HTML,
  browser chunks and source maps for positive-control server-only secret markers.

## Files and tests

Core: new portable function/action/codec contracts; `Hooks`, `spi/HookRuntime`.
React boundary: `ReactHooks`, `Forms`, new server-reference binding/registration
classes, `ReactServer.StreamOptions`, `React.RootOptions` or hydration-specific options.
Proof: `contract` records/codecs, `server/NoteActions` + `ServerEntry`,
`client/NotesForm.jx` + `ClientEntry`, action manifest/registry, POST host,
browser callServer wiring, new SSR entry/worker and webpack SSR config.

Tests must assert denial causes **no mutation**, not just error text: unknown IDs,
export suffixes, wrong build/schema, unauthenticated/CSRF/cross-tenant requests,
tampered previous state and oversized/malformed input. Two authenticated requests
settled in reverse order must retain separate identities, including on rejection
and cancellation. Add disconnect-after-commit/idempotent-retry and positive-control
production redaction. None of these are currently implemented by the existing
read-only Flight proof.

## Primary sources

- https://react.dev/reference/rsc/server-functions (framework APIs are version pinned)
- https://react.dev/reference/rsc/use-server (untrusted arguments, authorization,
  supported transport values and progressive forms)
- https://react.dev/reference/react/useActionState (permalink and destination identity)
- https://react.dev/reference/react-dom/client/hydrateRoot (formState must match SSR)
- Installed server.node:6836–6897/7128; client.node:852–1015/5524;
  react-dom-server.node:4266–4310/9360/11228; react-dom-client:8851/31229.

This design uses public transport functions and documented runtime contracts; the
installed source is evidence for the pinned protocol behavior, not permission to
reach into private React objects or patch vendor internals.
