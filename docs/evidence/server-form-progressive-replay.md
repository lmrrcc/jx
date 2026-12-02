# Suspended-hydration form replay

R-30 follow-up to the already exercised native POST/permalink, automatic identity
and delayed-bootstrap hydration contract. Local source `1d9d957` passes the actual
Java/TeaVM, native React and Chrome checks below. Integration, scoped mutation,
the push gate and Verify remain pending; R-30 is partial.

This proof starts the actual React hydration root, but holds the form subtree
behind a public Suspense/use boundary. Two real submit events must remain queued
without navigation or a server write. After release, native React must replay
their captured FormData in order through useActionState, so the second submission
receives the first result as previous state. Changing the input again after both
submissions must not change either captured payload. The real form/main/result
DOM must survive hydration, and a subsequent submission must remain usable.

The initial native oracle disproved the assumption that a direct Server Function
would queue here: its actual form POST/permalink metadata causes navigation and
the server had already recorded two writes. Both zero-write assertions failed;
this was an incorrect test hypothesis, not a JX defect. The log is
`/private/tmp/jx-server-form-progressive-replay-native-red.log`.

The queue applies to a client callback which invokes the actual server reference.
The revised native oracle passes both paths in 1.9 seconds. The Java consumer
uses `Hooks.useActionStateAsync(props.form().action()::call, initial)` in a separate
component, so hook order remains unconditional. The original direct-server
component and its POST/permalink contract remain exercised separately. Both paths
use the existing verified request context and authoritative domain mutation.
The fixture's props schema changes to `notes-postback-props.v2` for its explicit
boolean selector. No public runtime API changes. No private React fields,
synthetic replay queue, custom refetch or cache-refresh equivalence is permitted.
The gate is test-only host instrumentation, not a new application API.

Node and Web Stream HTML rendering and actual development StrictMode remain
separate observable paths. Existing no-JavaScript and ordinary hydration checks
must remain green. This slice adds no pair credit and does not close R-30 or the
distinct server-cache owner/invalidation gap.

## Executed evidence

- Maven package passes 185 JVM tests (89 core, 4 React, 66 compiler and 26 plugin)
  and independently compiled client, server and normal-React SSR TeaVM consumers
  in 19.533 seconds.
- After the native oracle, the focused React/JX journey passes 4/4 Chrome checks
  in 2.7 seconds, covering pipeable and readable HTML streams.
- `npm run test:server-functions` passes six Node registry/provenance checks,
  54 production Chrome checks in 20.4 seconds, then 18 checks against the actual
  development React build in 8.6 seconds. Four new replay checks run in each build;
  the existing native POST, path/permalink identity, mutation authority, request
  isolation and deferred-child checks remain green. These are execution receipts,
  not latency claims; the command leaves proof bundles in development mode.
- An independent source review found no concrete blocker. It is separate from
  the execution results; no new production runtime behavior was needed.

The [Java client action](../../tests/rsc-proof/client/src/main/jx/jx/fixture/rsc/client/ReplayPostbackForm.jx)
calls the existing typed server handle. The
[shared browser witness](../../tests/rsc-proof/actions/tests/progressive-replay.spec.js)
checks zero writes/requests/navigation while held, two distinct submitted payloads,
the second result at version two, three retained DOM nodes, untouched sibling
forms and a third successful submission after replay. A server version check
rejects stale previous state, so success at version two also proves that React
supplies the first result to the second invocation.

The host's `data-hydrated` attribute observes the outer committed component;
the nested form is still dehydrated until its explicit gate resolves. The fixture
does not inspect a React replay queue or manufacture a submit event. Ordinary
browser clicks invoke React's own handling and the actual authorized HTTP action.

Logs: `/private/tmp/jx-server-form-progressive-replay-build.log`,
`/private/tmp/jx-server-form-progressive-replay-focused.log` and
`/private/tmp/jx-server-form-progressive-replay-results.log`. The earlier native
hypothesis failure and corrected oracle are recorded separately. Buffering,
decoder admission and production identity-provider/deployment limits of the
original Server Functions proof remain open; this is not a general streaming host.

Primary contracts: [useActionState](https://react.dev/reference/react/useActionState)
and [form actions](https://react.dev/reference/react-dom/components/form).
