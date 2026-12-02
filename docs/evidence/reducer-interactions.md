# Reducer forms and keyed ownership — R-27-06

2 December 2026. Luca prioritised the low interaction coverage after branch
consolidation. This slice extends the accepted 83-pair baseline on `a5eddd4` with
two real application scenarios and 31 new executed witnesses. No feature is
removed from the 6,328 active-pair denominator and no applicability exclusion is
introduced. React runtime behavior is unchanged. The development worker also
retains its valid compilation cache after rejected Java input, as qualified below.

`combined-reducer-form` has 16 named witnesses. Controlled text, checkbox, radio,
select and textarea inputs share one immutable reducer snapshot. Native submit
captures the latest fields, keeps the actual form DOM and URL, and retains its
receipt through later edits and a multi-field reset. A Context policy change
preserves the draft, rejects an invalid submission, focuses the same input and
accepts the repaired draft under the new policy. Memoized quote dependencies
restart their effect only when the relevant fields change; unrelated notes do
not replace the quote. Conditional removal cleans up the effect and remount
starts a fresh reducer under the current provider.

`combined-reducer-identity` has 15 named witnesses. Two keyed reducer owners retain
independent drafts, queued totals, generated input IDs and ref-owned invocation
counters through reordering. Labels keep their native input associations, and
real DOM nodes retain identity. Stable callbacks dispatch against current reducer
state without rendering the memoized action child or replacing subscriptions.
Layout effects read the attached input after its controlled value commits; two
queued actions produce one final layout observation. Prop updates retain state
and IDs. Context changes replace the step callback. Removal and key replacement
reset that owner while preserving the sibling's state, DOM and ID.

Each witness is an `interaction(...)` assertion block in the common browser spec.
Some blocks repeat a witness to check both retention and reset; the reporter
counts the pair once and invalidates all of its markers if the case later fails.
Every pair claims client, hydration and lazy modes on both React and JX. Static
HTML equality is checked independently and earns no interactive-pair credit.

## Qualification

JDK 25 and the pinned Maven/TeaVM pipeline compile both Java/.jx scenarios. The
selected reactor's tests and packaging pass. The first sandboxed run could not
bind the development service's loopback ports; the permitted run passes without
changing those tests. The native React reference passed all eight focused mode
checks in 8.7 seconds, followed by eight JX checks in 15.9 seconds. The complete
matrix then passed **1,169 checks**, with **223 declared mode exclusions** across
174 cases, in 4.9 minutes. Both recorded tables add only the two new cases and
31 witnesses; every earlier result is unchanged. There are **114/6,328** active
pairs with complete declared-mode evidence (about 1.80%), leaving **6,214** open.
The isolated four-mode JX mutation baseline passed, then all three selected
mutations were detected: **three killed, zero survived, zero unusable**. The
positional-key error was inspected: after reordering, row `a` received the other
row's count `1` instead of retaining `3`.

The final spec moves its existing visible count assertion ahead of the callback
lifecycle audit. Against the retained stale-callback bundle, that order reports
expected `9`, received `5` in client, hydration and lazy modes. No assertion is
removed. The restored Java/.jx sources were compared byte-for-byte with the
working tree and rebuilt through javac/TeaVM and all bench bundles. Both complete
scenarios then passed in all eight React/JX projects: **16 checks in 23.3 seconds**
with the final assertion order. The full 26-step local gate and Verify acceptance
are recorded with the delivery PR; this scoped evidence does not close R-27.

The delivery CI exposed an unnecessary development-cache reset: one superseded
source snapshot failed javac without changing the committed class tree, yet the
next valid save recompiled all 2,312 methods instead of the usual 14. The browser
soak now checks cache retention after its explicit invalid-Java/recovery sequence;
the new assertion reproduced the defect locally (2,312 methods, expected fewer
than 231.2). The worker retains its last successful cache when javac returns
diagnostics. Exceptions and incomplete TeaVM generations still invalidate it;
class deletion and the existing 256-generation bound still reset it. Error
reporting and all previous soak assertions remain enabled.
The selected Maven reactor passes with its tests (32.453 seconds), and the
corrected browser soak passes in 1.1 minutes. Its recovery compiles 14 methods
at generation 107; later class renaming correctly resets the cache.

Three curated mutations exercise the interactions themselves:

| Mutation | Required observation |
| --- | --- |
| `reducer-form-stale-submit` | A receipt must contain the edited reducer fields rather than the initial defaults. |
| `reducer-list-positional-key` | Reordering must preserve each row's own draft, state and native input rather than transferring the positional owner's state. |
| `reducer-list-stale-callback` | The retained callback must dispatch the new Context step after the provider changes. |

The mutation runner requires a passing unmutated baseline. A timeout, failed
browser launch or incomplete report is unusable and cannot earn mutation credit.
These selected probes do not qualify the complete curated mutation registry.

Run the focused checks after the ordinary Maven build and bench bundles:

```sh
npx playwright test -c tests/conformance/playwright.config.js -g 'combined-reducer-(form|identity)'
java tools/MutateBench.java --only reducer-form-stale-submit,reducer-list-positional-key,reducer-list-stale-callback --keep
```

The next R-27 slices prioritise external-store/Context/effect-event ownership,
Suspense/transition/error recovery and cross-mode hydration/lazy interactions.
The full inventory remains open. Native advanced class-state preservation stays
deferred; this slice makes no hot-reload, cross-browser or GA completion claim.
