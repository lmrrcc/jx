# R-28-04b4 Pure class checkpoint contract

26 November 2026. Source-first design from nullable checkpoint baseline `7a4fafc`.
No new implementation or execution is claimed yet. Candidate decoder preflight,
hidden own updates and complete discarded/incoming ownership remain separate.

React's default PureComponent shallowly compares props/state and still responds
to changed consumed context. Its public rendering contract requires unchanged
inputs to produce unchanged output. A custom shouldComponentUpdate overrides
that default and React reports its development warning.
[PureComponent reference](https://react.dev/reference/react/PureComponent),
[class update policy](https://react.dev/reference/react/Component#shouldcomponentupdate).

## Actual current blocker

In this baseline `ReactClasses.constructor` enables should-update only when the
descriptor declares that lifecycle/policy. Checkpointing does not itself force a
should-update override. The actual default-Pure blocker is instead the fresh
enumerable `__jxCheckpointAttempt` object added by each owner render: React sees
a changed prop and cannot perform its ordinary equal-fields bailout.

The root Context token and owner registration do not depend on that attempt.
They remain required for both Pure variants, including portal/external-root
validation, lifetime/disconnection, incoming ownership and bounds.

## Bounded implementation contract

- Admit the already explicit typed StateCodec for Pure descriptors, preserving
  nullable/Presence/schema validation. No implicit serializer is added.
- A Pure descriptor with no explicit should-update policy gets no changing
  attempt prop and no skipped-attempt promotion. React's native PureComponent
  implementation remains the only shallow comparator; no Java/JS clone of its
  comparison, artificial lifecycle or forced render is introduced.
- Own renders/commit lifecycles and queued-update/force callbacks publish their
  existing committed snapshots. An ordinary Pure props-only bailout has unchanged
  shallow state fields, so its existing payload remains valid under the required
  immutable state/codec contract. Codecs must encode declared state values, not
  object identity, mutable resources or ambient state; nested referenced values
  must not be mutated in place and then treated as a Pure update.
- A Pure descriptor with an explicit native should-update lifecycle or typed
  policy keeps the exact-attempt path already used for normal classes. Only this
  explicit variant may emit the same custom-policy warning as actual React.
- An abandoned derived/render attempt remains in the journal until a matching
  own commit or lifetime removal. Equal-props bailouts, another owner commit or
  descendant commits must not clear it or publish a speculative live value.
- Hidden/disconnected owners, unresolved pending updates and unmatched candidates
  continue rejecting capture. The absence of the Pure attempt prop must not
  disable root ownership, bounded journal admission or incoming validation.

## Required observable proof

1. Reproduce old Pure admission rejection. Then run a diagnostic admission-only
   candidate with the old changing-token behavior to expose the real equal-props
   bailout failure; a constructor rejection is not that rendering reproduction.
2. Compare actual native React Pure controls and JX: equal props, empty/same state
   patches, queued updates, callbacks, forceUpdate and consumed context changes.
   Equal-input cases retain DOM and Java ref identity with zero extra renders,
   commit callbacks or descendant effect lifecycles, and no default-Pure warning.
3. Preserve state through an independent TeaVM generation whose constructor has a
   different initial value; verify the old ref/DOM before replacement and fresh
   instances with continued interaction afterward.
4. Exercise derived props, an explicit custom Pure policy with native warning,
   and an abandoned derived attempt followed by an urgent committed equal-props
   or retained-descendant update. The latter must reject before dispose.
5. Exercise a hidden own update and deletion/reappearance boundaries; do not
   reinterpret an existing rejection as support. Run the unchanged runtime
   regressions after focused GREEN. Full integration/mutation/gate/Verify are
   separate coordinated checks, with no conformance pair credit in this slice.
