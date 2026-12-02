# Proposed native ownership for Java View creation

26 November 2026. **Acceptance plan with a partial implementation.** The ordinary
runtime construction SPI and native identity cache now have
[focused execution evidence](evidence/forwarded-view-creation.md). Hot binding
and the remaining criteria below are unfinished. The direct-owner materializer and its
remaining limits are described in [ADR 0008](decisions/0008-native-element-materialization.md).
This work belongs to the existing React diagnostics/lifecycle parity tasks; it
does not start the separate development compiler service or reduce the GA scope.

## Observable problem

Component A can create a `View`, retain it in a typed Java record, and pass that
record to component B. B returns the contained view. Constructing its native
element while B renders attributes creation to B, although the equivalent React
element was created by A. Inspecting arbitrary application props or inventing a
stack would conceal that difference. Public React `captureOwnerStack` reads
diagnostics; it provides no public operation to replace an element's creator.

The reproduction must use actual native React as the oracle, a nested Java props
record, and a failing descendant. Both the native and Java owner stacks must name
the original creator and exclude the forwarding component where React does. A
deep authored tree and a class creator/forwarder must have their own assertions.
Authored source locations remain a separate unfinished requirement.

## Proposed construction boundary

The current invocation-local instruction list remains private. A typed renderer
scope would additionally collect descriptions constructed by the current Java
component invocation, including descriptions not reachable through its returned
view. After the Java callback unwinds, the same native React component function
would materialize those descriptions while React still owns that invocation.
A generation-local native WeakMap, keyed by actual Java object identity, would
retain each successfully constructed native value for later forwarding.

This is a proposal, not a finalized public observer API. The core must remain
renderer-independent. Collection must cover direct public record construction,
ordinary Java factories, functional/class renders, and supported framework
extensions. Compiler-only registration cannot cover arbitrary Java constructors.
Record value equality must not collapse two equal descriptions created by
different components into one native creator.

The existing View records use compact constructors. Notification cannot inspect
`this` from such a constructor body: Java assigns the record fields afterward.
An implementation must validate and assign all fields before registration and
must not expose a partially initialized description. Notification, scope cleanup
and failure semantics require an explicit contract; unsupported JVM or concurrent
renderer behavior cannot depend on an unowned global listener.

Scopes must nest and restore in `finally`, including synchronous errors and
Suspense exits. Do not retain instruction plans, unfinished native values or
discarded invocation registries. Native values may be cached only after successful
construction. Outside-render values and explicit immediate `React.element` calls
need their own documented behavior; they cannot silently acquire the creator of
whichever later component first uses them.

## Cloning and provenance

Existing native elements, foreign elements and portals remain explicit opaque
boundaries. Reusing a description must not recreate its native value, discard its
creator, or remove React's ability to propagate context to a retained child.

Descriptions produced by key replacement and clone APIs must retain their source
element provenance. In particular, `Views.cloneClassProps` currently flattens
input and overrides into a new `ClassPropsView`; those values alone do not identify
the original native element or its creator. The design must preserve an actual
source relation and the existing create-defaults-then-clone-overrides phases.
Metadata containing only a component name or stack string is not provenance.

Public `React.cloneElement` preserves an element's owner when the clone does not
override its ref. A defined ref override intentionally transfers ownership to
the cloner in the pinned runtime. Internal path-only clones must leave `ref`
absent; authored explicit ref replacements must follow native behavior. Default
props, own-undefined, explicit null, keys, checked class refs and foreign elements
need differential coverage through both creation and cloning.

## Hot checkpoint paths

Creation ownership and mounted position are different identities. One memoized
description can appear at several positions, each with independent mounted state.
A cache of one native base element is insufficient for position-specific hot
metadata. Cloning only the outer element with `__jxPath` is also insufficient:
in `<section><Counter/></section>`, the nested Counter still has the old path,
and adding that metadata to the DOM section is unwanted.

A possible hot-only binding phase recursively copies the relevant native subtree
through public cloning while preserving every source creator. It assigns paths
only to the framework component boundaries that use them and retains the exact
bound native identity for unchanged uses. DOM, Fragment, provider, Suspense,
Activity and portal boundaries require deliberate handling; no private Fiber or
React element mutation is allowed. Production should retain a single base value
unless measured requirements establish another need.

The per-description/per-position cache must have an independent bound and a
retirement policy. HotReload's current 4096-owner admission checks count current
owners; they do not bound historical paths accumulated by one retained View.
An implementation must not evict an active/suspended use merely because an
aborted render proposed a different tree. Failure or incompatible structure must
produce an explicit reset/rejection, not opaque Java reuse across generations.

## Required evidence before acceptance

- Original creator A remains visible through a nested props record and forwarder
  B; B is absent where the native reference omits it. Cover functional and class
  parents, deep markup, an exported component and a foreign child.
- A retained View survives an unrelated parent pulse without child render/effect
  work; a context change still updates it. Two simultaneous uses have independent
  state, DOM and refs. Equal records created separately keep separate provenance.
- Clone/key operations preserve the original owner, while an explicit changed ref
  follows native clone ownership. Cover defaulted, absent, undefined and null
  props and the existing two-phase class clone behavior.
- First materialization failure leaves no false cached success; retry works.
  Throw/suspend after off-root construction, then render a sibling creator, to
  prove scope restoration. Discarded descriptions do not accumulate permanently.
- A real hot save with one memoized wrapped View used twice retains independent
  counters after keyed movement. Repeat with context/portal wrappers and an
  abandoned update, verifying only committed checkpoint state is restored.
- Repeated movement through more positions than the configured cache capacity
  demonstrates bounded retention and an explicit policy. No performance claim is
  made without a separate reproducible measurement.
- Existing native-owner, class/default/clone, portal, context, SSR, runtime and
  hot tests pass. Production owner-stack behavior stays native. No synthetic
  reconciliation component, extra hook, private React field or fabricated stack
  substitutes for these observations.

Any implementation must first reproduce the forwarded-creator mismatch, then
record the actual green differential assertions and focused mutations. None of
these proposed checks adds conformance pair credit merely through co-occurrence.
