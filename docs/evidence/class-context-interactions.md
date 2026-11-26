# Native class, context and Activity interaction witnesses

R-27-05a, source `8375ce3`, extends the existing differential `class-context`
journey with seven named, executed pair assertions. It changes no production API
or renderer. The original state/context/DOM checks remain, and the initial native
Strict Mode lifecycle sequence is now asserted explicitly for both class kinds.

| Witness | Coupled behavior checked |
| --- | --- |
| `class-strict-lifecycle` | A normal class mounts, cleans up and mounts again under development Strict Mode before interaction |
| `pure-strict-lifecycle` | A Pure class receives that same initial development lifecycle sequence |
| `class-context-bailout` | An unchanged provider preserves a class bailout; a new equal context object reveals already committed skipped state without replacing its DOM |
| `pure-context-bailout` | Equal provider identity preserves Pure's bailout; a new equal context object forces a native update while retaining state and DOM |
| `activity-pure-state` | Hiding cleans up a Pure class, a retained instance queues an update, and revealing retains its state, DOM and callback semantics |
| `activity-class-context` | A hidden class observes a provider change when revealed, while nested and default providers remain isolated |
| `activity-class-ref` | The actual instance retained through its class ref before hiding can update the owner that reappears |

Each witness runs against both ordinary React and compiled Java/JX in client,
hydration and lazy modes. A witness is emitted only after its assertions finish;
failure anywhere in the containing case cancels credit. Static mode compares
initial HTML and receives no interaction credit. Feature co-occurrence alone
does not produce a witness, and no pair is marked inapplicable by this slice.

The focused selection passes **8 projects in 19.0 s**: six interactive runs and
two static comparisons. Its reporter independently records **7/6,328** active
pairs with all required mode/implementation evidence in that run. This number is
not added to a historical total until the complete matrix runs successfully.

The test-only worktree uses the unchanged compiled artifacts from `c06b3bc` in
the small-scalar worktree. Both Java and reference implementations were already
built and qualified there; the seven assertions change only the shared spec and
pair registry. No fresh JVM or TeaVM execution is claimed for this assertion-only
slice. Full matrix and publication receipts are recorded separately below.

## Complete matrix

The complete `BENCH_UPDATE=1 npm run test:bench` run on `8375ce3` passed
**1,089 checks, with 223 mode exclusions across 164 cases, in 4.3 minutes**.
Client totals are 162 reference / 161 JX; hydration 122, static HTML 128 and lazy
133 per side. The reporter recorded **71/6,328** active pairs with a passing
witness in every declared mode, leaving **6,257** active pairs without complete
evidence. This is the 64-witness combined baseline plus these seven new pairs;
it is not a statement that the current published branch already has 71 witnesses.

The ledger diff contains exactly seven interaction rows and one conformance case
row for the independently implemented small-scalar capability. Existing result
rows are unchanged. No failed, unexecuted or static interaction receives credit.
The full log is `/private/tmp/jx-class-context-interactions-full.log`; the focused
log is `/private/tmp/jx-class-context-interactions.log`.

No new mutation campaign, push gate or Verify is claimed. R-27 remains open:
seven specifically checked pairs do not establish general feature composition.
