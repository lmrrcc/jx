# Native Server Function postback and hydration

Source `35dc66a`, 25 November 2026. R-30-04b extends the
[typed client submission slice](server-functions.md). Local qualification is green;
integration, mutation qualification, the complete push gate and Verify are pending.
This remains a proposed explicit codec protocol, not the final G0 ABI or Spring
authentication/deployment qualification.

## Observable behavior

`PostbackForm.jx` calls
`Hooks.useActionState(ServerFormAction<S>, initial, permalink)`. The original
registered native reference reaches React unchanged. React generates the form
action, bound-state metadata and HTML markers; JX does not recreate those markers
or copy private reference fields. The existing two-argument API remains available.
Null omits the permalink, and the JX string bound is 2048 UTF-16 code units.

With JavaScript disabled, submitting the form navigates from `/start` to its
`/notes` permalink. The resulting HTML contains the committed result, and a second
native submission receives the preceding result as state. Three adjacent forms
prove that a different permalink, action ID or bound-argument signature does not
adopt that result. Their initial state remains unchanged.

The delayed-JavaScript case holds the actual bootstrap request until after native
POST. Releasing it hydrates that response using the same submitted state. Actual
input, result and main DOM nodes retain identity; the server write count stays one.
A subsequent hydrated submission commits once without navigation. A different
form retains its own stale version and receives the domain's explicit conflict
result, without overwriting either the other form's state or the stored note.

## Public boundary and host ownership

`ReactFormState.fromNative` borrows the pinned public `decodeFormState` result, or
its unchanged Flight-decoded counterpart. It accepts null for no submission and
validates the four-position native result with a string-codec state bound of
65,536 UTF-16 units, key/ID bounds of 4096 and a bound-argument count of 0–16.
It creates no markers, grants no authority and is not a Java state checkpoint.
The request/hydration owns the native value; it must not be mutated or globally
retained. Arbitrary React-serializable result types are outside this codec slice.

Additive overloads pass this value to `ReactServer.renderToPipeableStream`,
`ReactServer.renderToReadableStream`, `React.hydrate` and `React.hydrateStrict`.
Existing signatures and options records are unchanged. Create-root, static and
resume APIs do not offer an option their pinned implementations ignore.

The host preserves original multipart FormData for public `decodeAction` and
`decodeFormState`, executes the decoded action once in verified request context,
and creates one Flight envelope containing the tree and form state. Its exact
bytes are decoded in a separate normal-React SSR worker and in the browser. The
server-conditioned Flight process and normal-React HTML renderer do not share one
dispatcher. The HTML contains base64 Flight bytes, never submitted text
concatenated into executable script.

Webpack supplies literal, build-owned module IDs through its documented
`require.resolveWeak` API. Dynamic action and SSR exports retain original names
(`usedExports: false`); the native POST reproduction showed that renaming those
exports breaks even the ordinary React reference. The exact action manifest rejects
unknown own-property lookups before React's module/export fallback. The hydrated
argument decoder separately denies nested references. SSR `$ACTION_` metadata
remains in the DOM after hydration; the host strips those reserved fields from
application FormData just as native `decodeAction` does, without treating them as
application authority.

The loopback host checks session, exact Host/Origin, CSRF, build/schema and
operation metadata before decoding native POST. The handler checks note ownership,
authoritative version and scoped idempotency. All previous state remains untrusted.
Admission is capped at eight requests/jobs, input at 512 KiB, submitted native
fields at 20, each field at 65,536 UTF-16 units, Flight and HTML output separately
at 1 MiB, and each HTTP request at ten seconds. Server-issued test sessions are
not production identity-provider authentication.

## Executed evidence

- Maven package: **60 core, 2 React, 53 compiler and 15 plugin tests**, with the
  separate browser, action-server and normal-React SSR TeaVM consumers compiled.
- Production browser/HTTP suite: **24/24 checks**, 12 per React/JX side. Twelve
  checks belong to 04a; twelve newly cover native POST and delayed hydration for
  Node and Web Streams, three signature/permalink mismatch forms, concurrent
  users, and denied native requests. Denials include missing session, cross-tenant
  resource, Origin/CSRF/build/schema, duplicate fields, oversized field/body,
  altered previous state and an action export suffix, with zero writes.
- Existing RSC/cache/request-context regression: **28 Node + 4 Chrome checks**.
  Production error-redaction and server-only artifact positive controls in 04a
  remain green. Structural agent/baseline/gate-list checks are separate.

Logs: `/private/tmp/jx-server-function-postback-build.log`,
`/private/tmp/jx-server-function-postback-focused.log`, and
`/private/tmp/jx-server-function-postback-rsc.log`. Earlier native export-resolution
and retained-metadata RED probes reproduced on native React as well as JX before
the host corrections.

## Limits and next evidence

The fixed SSR tree does not suspend. Flight and HTML are buffered within their
caps; these tests do not establish production streaming composition or early
delivery. In the Java Web Stream path, the abort handle becomes available after
the shell promise resolves; cancellation of an arbitrarily suspended root remains
unqualified. The pinned public `decodeAction` has no `arraySizeLimit` option;
external byte/field/admission bounds do not establish a hard decoder CPU/memory
budget. Isolation for hostile decode workloads remains host work.

File submissions, broader wire values, generated directives/manifests, rolling
build recovery, production persistence/authentication, Spring integration and
arbitrary bound-argument authoring remain open. Explicit permalinks are exercised;
automatic path-based keys and StrictMode postback hydration need their own
witnesses. No new conformance-pair or G0-completion credit is assigned. Suggested
future mutations are dropping the permalink, dropping formState from SSR and
dropping it from hydration; none has been executed for this slice.

Primary contracts: [useActionState](https://react.dev/reference/react/useActionState),
[hydrateRoot](https://react.dev/reference/react-dom/client/hydrateRoot),
[Server Functions](https://react.dev/reference/rsc/server-functions), and
[webpack require.resolveWeak](https://webpack.js.org/api/module-methods/#requireresolveweak).
Public decoder and renderer implementations were inspected in pinned React
19.3.1 packages; no private Fiber or owner metadata is accessed.
