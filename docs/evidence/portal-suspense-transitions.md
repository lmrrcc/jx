# Portal suspension and live transition state

R-27-02d, source `538a2bc`, adds a Java-only consumer and an independent ordinary
React reference for the same interactive journey. No production renderer or API
changes are required for the measured behavior.

The portal starts closed, so both implementations can render and hydrate identical
initial HTML without accessing the document on the server. An event opens the
portal in the document body. Its mounted component owns a hook counter, a real
input ref, an uncontrolled draft and a layout effect. Pending data is an explicit
fixture-owned promise gate; no timer or network determines when it settles.
At most one pending gate is retained, superseded gates settle, and root disposal
settles the current gate. This is a test data source, not an HTTP cancellation API.

The shared test requires six combined behaviors:

| Witness | Observable behavior |
| --- | --- |
| `suspense-portal-hide` | An urgent resuspension displays the fallback and hides the portal while its original DOM remains connected; resolution reveals the same nodes |
| `suspense-portal-layout` | Hiding cleans the committed layout effect; revealing establishes it for the newly committed data |
| `suspense-portal-ref` | The input ref clears while content is hidden, then attaches to the same input |
| `suspense-retained-state` | The counter and typed draft survive suspension without a new mounted owner |
| `transition-portal-live` | A pending transition leaves the portal interactive; urgent counter and draft edits survive its eventual commit |
| `transition-suspense-retain` | Already revealed content stays visible without fallback or layout teardown while its replacement is suspended |

The final journey closes the portal during another pending transition, resolves
the old gate, verifies no portal reappears, then opens a new instance with fresh
state and DOM. Static checks compare only the initial closed markup and receive
no interaction credit.

The contract follows React's public [Suspense](https://react.dev/reference/react/Suspense),
[transition](https://react.dev/reference/react/useTransition) and
[portal](https://react.dev/reference/react-dom/createPortal) APIs. Exact development
effect counts are established by executing the pinned native runtime in each host
mode. Direct and hydrated roots repeat the reveal setup/cleanup/setup check;
the lazy route host produces only its cleanup/setup reconnect pair. The shared
spec requires the same exact native trace from JX in the matching mode. An initial
expectation that every host had the repeated trace failed on both lazy sides;
the correction preserves all assertions and does not change production behavior.

## Qualification

The unchanged production reactor plus the new Java consumer passes **213 JVM
tests** (104 core, 17 React, 73 compiler and 19 Maven plugin) and the actual TeaVM
client/host/route compilations in **32.373 s**. The first sandboxed attempt could
not open the existing HTTP test sockets; the same tests passed outside that
sandbox. No tests were disabled.

The focused comparison passes **8 projects in 11.7 s**, with all six witnesses
completed on both implementations in client, hydration and lazy modes. Its
reporter records only those six pairs, not a presumed aggregate total. Independent
source review found no concrete defect. This slice does not establish general
feature composition, production profiling, other-browser behavior, or hot-reload
preservation. No new mutation result is claimed. The publication-chain integration,
local push gate and Verify remain separate requirements.

The complete run on `538a2bc` passes **1,097 checks, with 223 mode exclusions
across 165 cases, in 5.3 minutes**. Client totals are 163 reference / 162 JX;
hydration 123, static HTML 129 and lazy 134 per side. All **77/6,328** declared
complete witnesses on this combined source stack pass, leaving 6,251 active
pairs without complete evidence. The result diff adds exactly one case and six
interaction rows; every existing result is unchanged. This total describes the
combined source stack, not the currently published branch. The full log is
`/private/tmp/jx-portal-suspense-full.log`; focused and Maven logs are
`/private/tmp/jx-portal-suspense-focused.log` and
`/private/tmp/jx-portal-suspense-package.log`.
