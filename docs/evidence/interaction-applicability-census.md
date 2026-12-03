# R-27 applicability census

3 December 2026. This is an intermediate assessment record under the
[approved campaign](../approved-interaction-plan.md), not executable qualification.
The fixed baseline remains 113 features and 6,328 unordered pairs. PR104 merged
as `bce7b0b` with 193 qualified pairs; this census adds **zero** witnesses.

| Current inventory measure | Count |
| --- | ---: |
| Individually assessed pairs | 1,933 |
| Applicable pairs with an authored contract and counterexample | 1,393 |
| Individually justified non-applicable pairs | 540 |
| Pairs still requiring assessment | 4,395 |
| Existing executed pair witnesses, preserved unchanged | 193 |
| Applicable assessed pairs still without a witness | 1,200 |
| Unassessed or applicable pairs awaiting complete evidence | 5,595 |
| Upper bound on qualified pairs after current exclusions | 5,788 |

All 112 relationships of each feature below have been reviewed, preserving
previously witnessed decisions and counting overlaps only once:

- `useState`, `useReducer`, `useMemo` and `useCallback`;
- `useInsertionEffect`, `useLayoutEffect`, `useEffect` and `useEffectEvent`;
- `createContext`, `useContext` and `useSyncExternalStore`;
- `.jx` custom hooks and `useDebugValue`;
- all five release getters: React, React DOM, client, server and static.

The first checkpoint added 1,255 decisions: 1,190 applicable contracts and 65
exclusions. The release-getter review adds another 485 individual decisions:
10 applicable contracts and 475 exclusions. In total the census adds 1,740
decisions without changing any of the 193 executed witnesses.

Each exclusion explains why that particular operation has no joint contract
with the immutable release getter. Version-valued props, labels, URLs, callback
results and diagnostics are ordinary application data. Importing a compatible
package does not exercise the operation's lifecycle. These 540 pairs remain in
the denominator and earn no credit; no exclusions were inferred automatically.

The ten getter-to-getter pairs are applicable. Their contracts require direct
agreement between complete loaded release strings through native and JX exports,
including actual Node entry points for server/static metadata. Existing tests
that independently compare getters against pinned constants do not provide these
joint witnesses. Browser-capable pairs require all four modes and Node; pairs
involving server/static getters use the actual Node driver with individual mode
explanations. The pinned React DOM server implementation's
`ensureCorrectIsomorphicReactVersion` guard also checks the React release before
renderer use. That shared import check cannot qualify every renderer operation.

The exclusions already make the 6,202 target impossible on this fixed inventory:
even if every remaining pair qualifies, the upper bound is **5,788/6,328**, or
about **91.47%**, 414 pairs below the target. The approved plan explicitly requires
continuing until every applicable pair is qualified in this situation. The 98%
gate must remain unmet; neither the denominator nor the exclusion rules change.

The contracts cover per-call and per-instance ownership, immutable captured
values, current callbacks, scoped Context propagation, store consistency,
subscription transfer and disposal, committed DOM observations and server-side
suppression or request isolation. A contract is a proposed acceptance criterion:
it is not a claim that the native reference or JX implementation has passed it.
Any defect or missing behavior discovered while implementing it remains a gap,
not a reason to exclude the pair.

## Review boundaries

The [feature ledger](conformance.tsv), actual consumer sources and public typed
APIs determine what each baseline ID means. The review corrected drafts against
those boundaries before importing them:

- `jsx:async-functions` is `Async.run`/`Async.await` in Java. Five draft contracts
  that had described async server components now specify captured inputs,
  controlled continuation and current owner state in all three browser modes.
- Component spreads supply a whole typed `Props` record. DOM `Attributes`
  spreads support source-order overrides. The contracts use those existing
  forms; they do not require untyped component field merging.
- Provider-copy behavior uses the existing typed clone of a provider-owning
  component. It does not require a new overload for copying an opaque provider
  description.
- Native form-reset requests run inside a transition or action, including
  commands initiated by an effect-owned consumer.
- Seventeen draft contracts for module resources and `act` now require client,
  hydration and lazy execution. Owning a convenient client-only fixture was not
  sufficient justification for omitting the other browser modes.
- `useDebugValue`'s existing case checks hook behavior, but does not inspect the
  label. The new contracts require actual native hook inspection and deferred
  formatting, including proof that inspection does not dispatch actions,
  reconnect resources or expose speculative values. This is still an evidence
  gap; label assertions have not been executed by this census.

Native restrictions were checked against the pinned implementation and primary
documentation: [insertion effects](https://react.dev/reference/react/useInsertionEffect),
[owner stacks](https://react.dev/reference/react/captureOwnerStack),
[debug formatting](https://react.dev/reference/react/useDebugValue),
[synchronous flushing](https://react.dev/reference/react-dom/flushSync) and
[visual transitions](https://react.dev/reference/react/ViewTransition).
The insertion/metadata contract uses the documented interaction between
[document color-scheme metadata](https://html.spec.whatwg.org/multipage/semantics.html#meta-color-scheme)
and the [CSS color-scheme property](https://www.w3.org/TR/css-color-adjust-1/#color-scheme-prop).
These sources inform proposed contracts; they do not replace differential tests.

Browser contracts require client, hydration and lazy modes unless the operation
itself owns a specific root lifecycle. Real Node renderer contracts use the
bench's Node-backed client-project driver and individually exclude unrelated
browser routes. Contracts that include hydration require it explicitly. Static
markup does not qualify effects, event delivery, subscriptions or inspection.

## Inventory checks and continuation

The importer verified byte-identical baseline features, baseline hash and
executable interaction registrations, preserving all 193 executed assessment
rows and every previously imported census decision exactly. It copied
individually authored decisions only. It did not infer
contracts, exclusions, equivalences or witnesses from a Cartesian product.

`java tools/GenerateInteractions.java --write` regenerates all 6,328 rows.
`--check` passes its deterministic inventory, malformed-decision, missing-mode,
counterexample and no-credit checks, including valid unwitnessed contracts and
reasoned exclusions. Agent/document-link checks, baseline evidence structure and
the shared 41-step pre-push/CI definition also pass. These are metadata checks;
they do not execute the new contracts. The complete delivery gate remains required on each pushed
commit; its receipt is recorded with the delivery PR. No new behavioral or
consumer-mutation result is claimed for these assessment-only changes.

The first push gate stopped at its evidence-mutation baseline: the reporter test
still expected all 6,328 pairs to be missing before any execution, even after the
census added 65 valid exclusions. The actual 6,263 missing / 65 non-applicable /
zero qualified result was correct. The fixture now asserts the complete count
partition against the authored exclusions while keeping the denominator fixed.
The reproduced failure becomes **32 passing reporter checks**. All **eight
evidence-accounting mutants are killed by assertions**, with a passing unmutated
baseline and restored checks and zero survivors or unusable outcomes. A sandboxed
attempt could not inspect process descendants; the same mutation command passes
with process access. Failed baseline and restoration checks now include the
command, exit code and a bounded log excerpt before scratch cleanup, so failures
retain their diagnosis. The failed push published nothing; the complete gate
must run again on the corrected commit.

Finish the remaining 4,395 individual assessments before adding further
behavioral families. Then implement the assessed contracts with independent
native React references, typed Java/.jx consumers, named shared assertions and
relevant mutations. Keep the 1,582 / 3,164 / 4,746 / 6,202 qualification checkpoints
and final 98% gate separate from assessment counts. Neither this checkpoint nor
the preceding 193-pair delivery completes R-27 or the broader GA roadmap.
