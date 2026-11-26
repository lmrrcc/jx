# Suspended-hydration form replay

R-30 follow-up to the already exercised native POST/permalink, automatic identity
and delayed-bootstrap hydration contract. The native callback-action oracle
passes two Chrome checks (Node and Web Stream HTML); Java qualification is pending.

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

Primary contracts: [useActionState](https://react.dev/reference/react/useActionState)
and [form actions](https://react.dev/reference/react-dom/components/form).
