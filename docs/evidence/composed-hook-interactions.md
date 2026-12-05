# Composed-hook ownership — R-27-08

3 December 2026. This slice follows the 157-pair baseline and PR103's fixed
inventory/reporting infrastructure, merged as `1d997c6`. It adds 36 individually
authored contracts and executable witnesses. The fixed denominator remains 6,328;
no pair is excluded and no new public runtime API is introduced.

`combined-composed-hooks` calls the same Java custom hook twice in each of two
mounted owners. Each call owns its draft, reducer queue, generated ID, DOM ref,
memoized quote, callback, notification count and subscriptions. The native React
reference implements the same consumer independently.

The assertion phases prove:

- Strict replay balances every call's reader and notification observer, with one
  notification delivery per call and independently retained counters.
- Two queued actions compose state and reducer updates. The event keeps its old
  immutable render values; layout reads the final attached input value, and passive
  effects replace only the affected call's committed quote.
- Changing one Context provider refreshes both local consumers' memo dependencies,
  callback deltas and effects while preserving their drafts and the sibling scope.
- Effect events read current reducer state and derived values through unchanged
  subscriptions. Receipt-only state updates preserve quote identity and do not
  restart its effects. Renamed props reach the existing callbacks.
- Switching one owner's source transfers its two readers and observers. Later
  old-source notifications affect only the sibling; new actions use the selected
  store's current snapshot without resetting the accumulated reducer state.
- Reordering retains all four input nodes, IDs, drafts and call slots. Key replacement
  resets just the selected owner. Conditional removal closes its subscriptions and
  disconnects its input; remount reads a snapshot published while absent and starts
  fresh local state.

Each witness names its concrete assertion phase in the spec. The pair assessments
record the observable contract and a counterexample. All require React and JX in
client, hydration and lazy modes. Static rendering compares initial markup but
earns no interactive or lifecycle credit.

Validation completed before the delivery commit:

- The selected Maven reactor install passes through `.jx`, generated Java, javac
  and all three TeaVM application builds. The first sandboxed attempt could not
  bind the development protocol's local sockets; the same tests pass with socket
  access.
- The native React case passes first; then all eight focused projects pass in
  17.4 seconds under the existing timeouts and worker limits.
- The full matrix passes **1,193 checks / 223 exclusions / 177 cases** in 6.3
  minutes. Its executed report qualifies **193/6,328 pairs**, leaving **6,135**
  missing. Golden changes are exactly one case row and 36 witness rows; all prior
  outcomes are unchanged.

The new mutations replace functional draft updates with a captured render snapshot
and remove callback dependencies on the Context/store delta. The completed scoped
`MutateBench` run reports **2 killed, 0 survived, 0 unusable**, with a passing
unmutated baseline and passing restored sources. Both defects fail explicit
`combined-composed-hooks` assertions. The first campaign is not accepted: its
restored run timed out in the existing `server-bootstrap` CSP case. That unchanged
case then passed alone in 8.7 seconds, and the fresh complete campaign passed with
the same timeouts and worker limits. The complete commit-specific gate and CI
receipt are recorded with the delivery PR.

The follow-up applicability review also reproduced a checker defect: its negative
fixtures assumed the first assessment already had a witness. An individually
assessed but unwitnessed pair can sort before it. The checks now select an actual
witnessed pair explicitly, reject exclusions that retain witnesses, and accept
unwitnessed contracts and reasoned exclusions without creating evidence. Both the
current inventory and an isolated draft census pass these checks; the draft adds
no pair credit to this delivery.

Repeat the focused consumer after a normal build:

```sh
npx playwright test -c tests/conformance/playwright.config.js --grep 'combined-composed-hooks:'
java tools/MutateBench.java --only composed-hook-snapshot-update,composed-hook-stale-policy --keep
```

The applicability census and behavioral campaign remain incomplete. This slice
does not meet the 1,582-pair checkpoint or the final 6,202-pair qualification gate,
and does not qualify additional browser/OS targets or close GA-18/R-31.

Delivery accepted in [PR104](https://github.com/lmrrcc/jx/pull/104), merged as
`bce7b0b` on 3 December. The exact pushed head
`57db034b6a5aa03d4e651df2e59d29eec67fa1b3` passes all 41 local Verify steps in
1,673 seconds and both GitHub Verify runs:
[push](https://github.com/lmrrcc/jx/actions/runs/47148728861) and
[pull request](https://github.com/lmrrcc/jx/actions/runs/47148934928).
Both `framework` aggregators accept eight coherent shards, 1,416 outcomes and
193 qualified pairs. The PR run verifies synthetic merge
`b10cadba16adc0eb7bd41bbb3409471323b53bac`; the push run verifies the exact source
head. Its last shard waited during Chrome installation, then passed without a
test retry or timeout change. The merged tree matches the tested source tree,
and the source branch was retired. The user's separate `App.jx` edit is preserved.
