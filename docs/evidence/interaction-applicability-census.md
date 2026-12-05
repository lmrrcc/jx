# R-27 applicability census

5 December 2026. This is the complete applicability assessment under the
[approved campaign](../approved-interaction-plan.md), not executable qualification.
The fixed baseline remains 113 features and 6,328 unordered pairs. PR104 merged
as `bce7b0b` with 193 qualified pairs; this census adds **zero** witnesses.

| Current inventory measure | Count |
| --- | ---: |
| Individually assessed pairs | 6,328 |
| Applicable pairs with an authored contract and counterexample | 5,526 |
| Individually justified non-applicable pairs | 802 |
| Pairs still requiring assessment | 0 |
| Existing executed pair witnesses, preserved unchanged | 193 |
| Applicable assessed pairs still without a witness | 5,333 |
| Applicable pairs awaiting complete evidence | 5,333 |
| Upper bound on qualified pairs after current exclusions | 5,526 |

All 112 relationships of each feature below have been reviewed, preserving
previously witnessed decisions and counting overlaps only once:

- `useState`, `useReducer`, `useMemo` and `useCallback`;
- `useInsertionEffect`, `useLayoutEffect`, `useEffect` and `useEffectEvent`;
- `createContext`, `useContext` and `useSyncExternalStore`;
- `.jx` custom hooks and `useDebugValue`;
- all five release getters: React, React DOM, client, server and static;
- `useRef`, `useId` and `useImperativeHandle`;
- `useTransition`, `startTransition` and `useDeferredValue`;
- `useOptimistic`, `useActionState` and `use`;
- `Suspense`, Java async functions, `addTransitionType` and `.jx` keys;
- list rendering, `Children`, `Fragment` and typed element cloning;
- component memoization, prop updates and function-valued props;
- element factories, child-slot identity and child-value normalization;
- typed component children props;
- conditional rendering and default/optional props;
- dynamic, generic and namespace-qualified components;
- props spreads, functional ref props and callback refs;
- text/entities and DOM attributes;
- typed styles and SVG;
- controlled text/number inputs and controlled checkboxes;
- uncontrolled inputs and radio/select/textarea controls;
- form submission and function actions;
- event payloads and default/propagation control;
- capture-phase and mouse events;
- keyboard events and the focus/pointer/touch/wheel family;
- composition/clipboard/drag and media/animation events;
- custom elements, explicit raw HTML and element refs;
- document metadata, resource elements and error reporting;
- fresh client roots and hydration;
- portals, Component and PureComponent;
- Activity, StrictMode, Profiler, lazy and ViewTransition;
- constructed and forwarded refs, element recognition and owner diagnostics;
- all three JSX-runtime exports, act, flushing and batching;
- form reset, legacy form state and nearest-form status;
- all six resource commands and all ten server/static renderer operations.

This covers all 113 frozen feature IDs, including every cross-family pair.

The first checkpoint added 1,255 decisions: 1,190 applicable contracts and 65
exclusions. The release-getter review adds another 485 individual decisions:
10 applicable contracts and 475 exclusions. Ref and ID review adds 179 decisions:
169 applicable contracts and ten exclusions. Imperative handles and the three
transition/deferred features add 346 decisions: 330 applicable contracts and
16 exclusions. Optimistic/action-state review adds 170 decisions: 166 applicable
contracts and four exclusions. Promise/Context resource reads add 85 decisions:
83 applicable contracts and two exclusions. Suspense, Java async functions,
transition types and keys add 325 decisions: 301 applicable contracts and 24
exclusions. Lists, Children, Fragments and typed cloning add 313 decisions:
311 applicable contracts and two exclusions. Memoization, prop updates and
function-valued props add 227 decisions: 225 applicable contracts and two
exclusions. Element factories, child slots and child values add 219 decisions:
216 applicable contracts and three exclusions. Component children props add 71
applicable contracts and no exclusions. Conditional rendering and default props
add 139 decisions: 136 applicable contracts and three exclusions. Dynamic,
generic and namespace-qualified components add 201 applicable decisions with no
exclusions. Props spreads, functional ref props and callback refs add another
191 applicable decisions with no exclusions. Text/entities and DOM attributes
add 123 decisions: 121 applicable contracts and two exclusions. Styles and SVG
add 119 decisions: 113 applicable contracts and six exclusions. Controlled inputs
and checkboxes add 113 decisions: 111 applicable contracts and two exclusions.
Uncontrolled inputs and choice controls add 110 decisions: 108 applicable
contracts and two exclusions.
Form submission and function actions add 106 decisions: 104 applicable contracts
and two exclusions. Event payloads and default/propagation control add 101
decisions: 78 applicable contracts and 23 exclusions. Capture-phase and mouse
events add 97 decisions: 73 applicable contracts and 24 exclusions. Keyboard and
focus/pointer/touch/wheel events add 95 decisions: 71 applicable contracts and
24 exclusions. Composition/clipboard/drag and media/animation events add 91
decisions: 67 applicable contracts and 24 exclusions.
Custom elements, raw HTML, element refs, metadata, resources, error reporting and
fresh roots add 286 decisions: 273 applicable contracts and 13 exclusions.
Hydration, portals, both class kinds and the five remaining rendering boundaries
add 291 decisions: 274 applicable contracts and 17 exclusions.
The final refs, utilities, form aliases, resource commands and server-operation
review adds 397 decisions: 340 applicable contracts and 57 exclusions.
In total the census adds 6,135 decisions without changing any of the 193 executed
witnesses.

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

The ten further exclusions concern `useId` with head metadata, six resource-hint
operations, transition-type labels, owner stacks and element recognition. Each
explains why assigning an ID there adds ordinary application naming rather than
a joint allocation or accessibility contract. Resource *elements* remain
applicable: hoisted stylesheet rules can use escaped generated-ID selectors to
scope applied styles to their respective owners.

The next 22 exclusions concern the two transition starters, deferred values,
optimistic state, action state and resource reads with owner-stack capture and
element recognition, plus standalone
`startTransition` with ten Node server/static operations. Each identifies why
the pure diagnostic/classification operation or independently scheduled server
request has no joint client transition contract. In contrast, server
`useTransition` has an observable dispatcher restriction: pending is false and
invoking its starter fails before the callback runs. Server `useDeferredValue`
also has an observable initialization rule: an explicit initial value is used,
without a client background pass replacing it. Those renderer pairs remain
applicable and require direct Node assertions.

The latest 24 exclusions cover Suspense, async commands, transition types and
keys with the two pure diagnostic/classification operations, plus transition
types with ten server renderers and six eager hint APIs. Each names its own
boundary: no browser visual commit occurs in those server operations, and a
type label does not own a preload or initialization request. Resource elements
remain applicable because stylesheet readiness can delay a typed visual commit.

Two further exclusions concern list rendering and Fragment grouping with
owner-stack capture: neither defines a stable position/depth protocol in that
diagnostic. Children mapping and typed cloning remain applicable because their
description copies must preserve the original element-creation ownership,
subject to native explicit ref-replacement rules.

Two prop-update exclusions concern owner-stack capture and element recognition:
neither defines an observation of changed prop values. Function-valued props
remain applicable to both operations: descriptions created by a pure render
callback belong to the active React creation owner, and recognizing a function
must not invoke it or confuse it with the element it can return.

Three child-normalization exclusions concern child-slot identity with owner
stacks and element recognition, and scalar/empty child values with owner stacks.
Neither diagnostic observes a stable reconciliation index, and scalar values
do not create component owners. Element recognition remains applicable to child
values: text, empty values and collections must stay distinct from actual
element descriptions, including singleton collections.

Three further exclusions concern conditional rendering with owner stacks, and
default props with owner stacks and element recognition. Neither diagnostic
defines a branch-label/default-value protocol. Conditional rendering remains
applicable to element recognition because a valid component description must
stay valid even when its actual render result is null; recognition must not
invoke the component to determine that result.

Two further exclusions concern text/entities and scalar DOM attributes with
owner-stack capture. Neither operation creates a component owner. Rendering a
diagnostic as text or storing it in an attribute supplies ordinary application
data, not a distinct creation-ownership contract.

Six further exclusions pair styles and SVG with connection/DNS hints or owner
stacks. Connection and DNS hints neither fetch/apply CSS nor create SVG hosts;
later resource loading is a separate operation. CSS declarations and SVG host
namespaces also do not create component owners. Initialization/preload APIs that
actually load resources remain applicable, with contracts observing CSS cascade,
SVG image consumption or controlled modules installing styles/symbol definitions.

Two further exclusions concern controlled inputs and checkboxes with owner-stack
capture. Native value/checked tracking and default actions do not create component
owners; current control values in a diagnostic remain ordinary application data.

Two further exclusions pair uncontrolled inputs and radio/select/textarea controls
with owner-stack capture. Native draft ownership, grouping and selection do not
create component owners; displaying a current value in a diagnostic does not
establish a separate creation-ownership contract.

Two further exclusions concern form submission and function actions with
owner-stack capture. Event dispatch and action promise lifetime do not define a
new component owner or a stable submission-specific diagnostic protocol.

The next 23 exclusions concern event payloads and default/propagation control
with ten server rendering operations each, both features with owner-stack
capture, and propagation control with element recognition. Each server entry
identifies the absent DOM dispatch/default lifecycle: emitted HTML or server
stream cancellation cannot establish event payload, prevention or propagation
semantics. Form serialization and function-action encoding remain separate
contracts. Owner diagnostics and inert element recognition do not execute event
control. Payload classification remains applicable because actual Event and
EventTarget objects must stay distinct from React element descriptions.

Another 24 exclusions concern capture-phase and mouse events with the ten
server operations, owner-stack capture and element recognition. Each explains
why server output has no native phase/activation lifecycle or why the inert
diagnostic does not exercise event delivery. Browser mounting, hydration and
lazy attachment remain applicable, with actual mouse actions and native-supported
capture/replay behavior required rather than direct callback invocation.

Another 24 exclusions pair keyboard and focus/pointer/touch/wheel events with
the ten server operations, owner-stack capture and element recognition. Each
names the missing native input/focus lifecycle or the diagnostic's inert nature.
An HTML prelude cannot establish physical key delivery, related-target identity,
contact data, passive listener behavior or actual scrolling defaults.

The next 24 exclusions pair composition/clipboard/drag and media/animation events
with the ten server operations, owner-stack capture and element recognition.
Each identifies the missing native event store or browser-effect lifecycle, or
the diagnostic's inert nature. Server readiness does not establish drag-store
accessibility, clipboard lifetime, playback or animation completion.

Thirteen further exclusions concern custom elements, raw markup and DOM refs
with owner-stack capture; metadata with connection/DNS hints and form reset;
resource elements with connection/DNS hints; and DOM error reporting with
static-markup serialization and four fetch-only or connection hint APIs. Each
names the absent joint lifecycle. Actual resource initialization exceptions,
hydratable server failure instructions and metadata-established browser policy
remain applicable; their contracts require observable effects, not tag presence.

Seventeen more exclusions concern hydration of native non-hydratable static
markup; portals with the ten server operations, whose native renderers reject
portals; Activity, StrictMode and Profiler with owner-stack capture; and visual
transitions with owner stacks or connection/DNS hints. These native boundaries
are distinguished from missing JX behavior. Browser portal attachment after
hydration remains applicable, as do server ViewTransition metadata and naming.

The final 57 exclusions concern constructed refs with owner diagnostics; pure
element recognition and owner capture with unrelated commands/status operations;
act, flushSync and batching with each of the ten server operations; and form
reset with connection/DNS hints. Each names the absent native joint protocol.
Client queue flushing does not establish server readiness, and a resource hint
alone does not reset a form. These decisions remain distinct from missing JX
implementations or evidence.

The exclusions make the 6,202 target impossible on this fixed inventory:
even if every applicable pair qualifies, the upper bound is **5,526/6,328**, or
about **87.33%**, 676 pairs below the target. The approved plan explicitly requires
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
- Ref drafts are read by commands or effects. Commands copy immutable snapshots
  into state before a UI commit; application rendering does not read mutable ref
  contents. Server/ref contracts require test-only observation of actual hook
  cells after renderer work, proving request-local identity and initialization.
  That observer is still an implementation and evidence gap, not a witness.
- Native `createRef`, `forwardRef` and JSX-runtime references are compared with
  their documented JX equivalents: constructed typed ref holders, ref props and
  `.jx` lowering. They do not require new Java API names or a different renderer.
- Generated IDs identify accessibility and DOM relationships, not list keys or
  resource-cache keys. Server/ID contracts explicitly include real browser
  hydration when they assert retained IDs and nodes. Initial static checks can
  prove serialized relationships only; browser modes prove updates and events.
  The current generic static wrapper compares whole markup and does not execute
  named pair assertions. Contracts requiring static evidence still need an
  explicit assertion path; existing markup comparisons earn no new credit.
- Imperative-handle factories run at commitment, never during server rendering.
  Holder transfer, Activity hiding/reveal and disposal contracts distinguish
  live attached targets from retained state and from animation snapshots.
- Controlled inputs stay urgent outside transitions. Post-await updates reenter
  transition context explicitly. Generation/disposal guards belong to the
  consumer; React is not credited with automatically cancelling stale actions.
  Overlapping transitions may be entangled, so contracts do not require
  independent pending completion. Owned promises must still settle on disposal.
- Deferred rendering uses stable immutable source values and controlled
  readiness, with no fixed delay or claim that deferral cancels network requests.
  Hints issued by background attempts retain native eager/deduplicated behavior;
  they are not effect receipts and are not rolled back with an abandoned view.
- Optimistic reducers stay pure and rebase on the current authoritative value.
  Returned validation/error state is distinct from an uncaught rejected action.
  Action-state rejection cancels queued bodies before execution; recovery uses
  a fresh mounted queue. Queued entries retain the action function captured at
  dispatch, while later dispatches use the newly committed function.
- Action-state server contracts follow the actual dispatcher rather than
  assuming it shares the transition/optimistic setter restrictions. Valid server
  rendering serializes initial or matching postback state without dispatching.
  Progressive state adoption uses existing bound Server Functions and the typed
  formState overloads on Node/Web streaming and hydration; other renderer
  contracts do not invent formState options that those JX APIs do not expose.
- `use` may read promises or Context conditionally or in loops; ordinary hook
  order remains fixed. Promise producers start outside rendering and keep a
  stable native thenable through retries, including attempts abandoned before
  the first mount. Initial suspended renders cannot be credited with committed
  refs or effects. Synchronous server contracts distinguish pending fallback
  from an explicit later render after the same observed promise has settled.
- Java async bodies run outside rendering. Borrowed event fields are copied
  before awaiting; post-await state transitions and form resets explicitly
  reenter the required action context. Disposal guards suppress publication,
  but do not claim automatic cancellation of the underlying producer.
- Transition types follow native commit boundaries and may combine for entangled
  work. A committed fallback consumes its causes; a later reveal does not
  automatically replay them. Tests must inspect actual visual callbacks and
  animation selection, not merely display application labels.
- Keys are local to their reconciliation container and combine with component
  type to determine identity. They are reserved metadata, not normal props or
  HTML attributes. Keyed remounts reset component ownership without restarting
  an already cached lazy module or changing a resource's URL-based identity.
- A collection occupies one surrounding child slot, including empty and
  singleton collections. Children traversal counts empty positions, omits them
  from flattened output and keeps elements/Fragments opaque. It must not invoke
  a component, start a lazy load or issue a child's resource hints.
- Fragment contracts use transparent grouping and native depth-sensitive state
  preservation. Ref contracts attach to the existing child DOM/class/handle
  APIs; they do not introduce the newer native FragmentInstance surface.
- Clone contracts stay within supported typed DOM/function/class descriptions.
  A props updater runs once per copy and remains pure when called in render;
  copying invokes no component or ref. Whole typed records replace functional
  props; raw class overrides distinguish omission, undefined and explicit null.
  Opaque Activity/portal/visual descriptions are exercised through cloned typed
  owner components, without adding unsupported clone overloads.
- Memoization is an optimization, not a guarantee of a fixed render count.
  Comparisons must preserve function/ref identity, current event behavior and
  state/Context updates that bypass a parent bailout. The pinned Node renderers
  render the wrapped component without invoking the memo comparator or retaining
  a cross-request memo cache; the ten server contracts assert those boundaries.
- Prop replacements are immutable snapshots. Queued actions keep the function
  selected at dispatch, while later committed handlers adopt new props. Pure
  render functions can create descriptions but do not acquire their own hook
  scope; ordinary action functions run only when explicitly invoked.
- Element construction and child normalization must not invoke components,
  attach refs, start lazy loaders or issue resource hints from unrendered owners.
  Empty values and nested collections preserve their surrounding child slots.
- The pinned native renderer validates supplied children before discarding
  empty-looking values for void inputs and explicit-HTML hosts. Title, option,
  textarea and resource text also have host-specific child rules. The current
  Java normalizer maps booleans and null to `View.Empty`; new contracts require
  checking that this does not erase native rejection/diagnostic distinctions.
  Source inspection identified this verification gap; no new runtime result or
  defect fix is claimed by the census.
- A component returning null remains mounted: its state and class ref can
  persist while its removed DOM refs clear. Actual component removal resets
  that ownership. Native uncontrolled drafts belong to removed hosts and do not
  survive merely because their rendering component remains mounted.
- The existing [class-defaults contract](../../jx-core/src/main/java/jx/ClassComponentType.java)
  is type-wide configuration, changed outside rendering; assignment schedules
  no render. Native `createElement` can resolve defaults during construction.
  Already resolved props keep those captures, while deliberately retained raw
  own-undefined inputs receive current defaults when React resolves them. Two
  earlier unwitnessed drafts were explicitly corrected: factory timing no longer
  treats native creation-time resolution as a defect, and child-value default
  assertions now identify native-default classes rather than implying every
  functional Java constructor uses the same null policy. No executable witness
  or frozen baseline changed.
- Dynamic components use stable typed descriptors; selecting or constructing a
  description never invokes the component. Equal display names or equal rendered
  HTML do not make distinct types interchangeable. Generic components keep the
  class non-generic, with typed `Props<T>` and `render<T>`; concurrent instances
  and server requests must retain their own values and callbacks. Tests must not
  change the type parameter of an existing stateful instance to bypass Java's
  type contract. Imported and fully qualified references to one declaration
  preserve its identity, while same-simple-name declarations in separate packages
  remain distinct. Native resource reuse still follows resource inputs rather
  than those component names or Java item types.
- DOM spreads merge immutable `Attributes` in source order; component spreads
  transport a complete typed Props record. They do not add field-by-field record
  merging or deep style merging. Typed ref convenience methods with null inputs
  add nothing; explicit removal is tested with a new snapshot omitting the ref.
  Ref-prop and callback contracts observe actual native hosts, not Java wrapper
  reference equality: the bridge can create separate borrowed Java handles for
  the same browser node. Callback refs preserve either returned cleanup or null
  detachment, with cleanup owned by each attachment even when one callback is
  reused across roots. Server rendering never attaches these browser refs, and
  shared resource cleanup does not imply deletion of the global resource.
- Authored text and quoted attributes decode the currently supported named and
  numeric entities once. Interpolated Java strings retain literal entity syntax;
  ordinary text never becomes raw HTML. Host-specific text rules for titles,
  styles, options and textareas still apply. Native DOM boolean attributes,
  `aria-*`/`data-*` strings and control properties have different omission and
  update rules. Resource contracts also compare declarative link/script
  attributes with the imperative API's actual lookup and reuse behavior.
- Style values use the existing finite numeric/string API and preserve insertion
  order where shorthand and longhand declarations interact. Browser contracts
  observe computed cascade, geometry and actual hit testing; they do not infer
  these outcomes from serialized CSS alone. SVG host context switches back to
  HTML inside `foreignObject`; SVG-local titles and resource-like tags are not
  automatically hoisted as HTML metadata/resources. Portals derive host context
  from their physical target, while events retain logical React ancestry.
- Controlled editing compares native selection for the chosen normalization
  policy rather than promising that arbitrary transformations preserve the caret.
  Pre-hydration edits are observed before attachment and after later real events
  or renders; tests must not invent replay of events React never received.
  Submitted payloads, later local drafts and action result state remain separate
  snapshots. Checkbox reset contracts compare the model, immediate native
  `checked`/`defaultChecked` properties and a later explicit controlled render;
  they must not add synchronization or synthetic changes absent from React.
- Uncontrolled drafts and native defaults are separate observations. Changing a
  default prop does not universally replace a dirty live value; input, textarea
  and select follow different native update/reset rules. Choice contracts use
  the supported scalar select surface and distinguish radio grouping by native
  form ownership from React event ancestry, including across portals. Hydration
  and action completion compare native control-specific behavior instead of
  imposing one generic initialization or reset rule on every field.
- Submit contracts use actual browser validation, implicit submission and
  submitter overrides. Preventing submission suppresses its function action,
  but transition work started by the handler can still produce native form
  status; a URL action remains distinct from a callable action. Action promises
  retain their real settlement, reset and error behavior. Server contracts
  compare native encoding of ordinary function actions without fabricating a
  Server Function endpoint. Pre-hydration replay requires actual native capture
  support, and no test may invent replay for an event React never observed.
- EventTarget identity follows the native node within one TeaVM generation;
  equal HTML ids do not identify replacement nodes. This does not imply Java
  identity between EventTarget and separately wrapped DomElement ref handles.
  Event values are read during the handler and copied for deferred work. Tests
  observe React cancellation flags and actual browser cancellation separately:
  a prevention predicate can be true for a noncancelable event, and native
  passive listener restrictions still apply. Capture and bubble use separate
  React dispatch objects, so flags cannot be assumed to transfer between phases
  without native cancellation.
- Capture contracts follow native event-family registration and listener lookup,
  including target-only scroll bubbling, custom Capture listener removal and
  synchronous changes between capture and bubble. Mouse contracts distinguish
  real input, keyboard-generated activation and explicit scripted dispatch.
  Native disabled-control suppression applies to the specified HTML control
  handlers; it is not a universal policy for custom elements. Enter/leave
  relationships follow actual mounted hosts and native common-ancestor rules.
- Keyboard contracts distinguish native normalized `key` from physical `code`,
  modifiers and repeat policy. Actual keys establish editing/navigation defaults;
  explicit KeyboardEvent probes establish only their stated dispatch behavior.
  Composition uses supported start/end events and consumer-owned policy, not an
  invented accessor or an untested OS IME claim. Focus is document-wide even
  across independent roots; event listener ownership remains root-specific.
  Pointer/touch/wheel contracts use existing typed fields and copied snapshots,
  preserve native passive restrictions and never infer a full user gesture from
  one scripted event. Activity reveal does not promise automatic focus recovery.
- Specialized-input contracts use the existing immutable bounded file snapshots
  and typed drag-effect accessors. Native stores can be protected or read-only;
  readback, accepted operations and actual drop delivery determine success.
  Snapshots remain independent of later source clearing/reset, with explicit
  byte budgets for reads. Two stale feature-ledger notes claiming that files or
  drag effects were absent have been corrected against the existing APIs and
  dedicated consumers; this does not add a feature or a pair witness.
  Media/animation contracts separate scripted callback probes from actual
  resource, playback and CSS completion. Neither preload, server readiness nor
  awaited act alone proves a browser effect completed. Removal or Activity hiding
  does not automatically imply media pause.
- Custom-element contracts use supported scalar props and explicit native test
  definitions. They distinguish property assignment from attributes, definition
  before mount from later upgrade, and React event registrations from unknown
  native custom listeners. No arbitrary-object prop or automatic form association
  API is assumed.
- `RawHtml.unsanitized` is an explicit trust boundary, not a sanitizer. Authored
  fixtures keep raw descendants separate from React-owned children, refs and
  hoisting. Native resource lookup can discover raw link/script nodes; finding an
  inert innerHTML script is not proof that it executed.
- DOM ref commands observe actual committed hosts. Java handle wrapper identity
  is not native node identity, and old borrowed handles do not automatically
  invalidate. Server serialization never constitutes ref attachment.
- Metadata and resources require actual placement, ownership and browser effects.
  Policy contracts install bounded CSP before controlled resources. Head placement
  does not create a new logical React owner, and resource lifetime can outlive an
  individual component or root.
- Root error contracts distinguish handler/script errors, caught/uncaught render
  failures and recoverable hydration diagnostics. Server failure contracts require
  their actual Node/Web entry point and browser recovery; static-markup exceptions
  alone do not prove DOM reporting. Fresh roots replace prior server hosts rather
  than implicitly hydrating any nonempty container.
- Hydration contracts use supported hydratable output and matching initial
  inputs, preserving actual node identity. Attribute mismatches are not assumed
  to repair eagerly. Native static markup is explicitly non-hydratable. Server
  portals are unsupported by the pinned renderer; browser portals retain logical
  React ownership despite separate physical targets/documents.
- Class constructors, render and updaters remain pure. Hooks belong in functional
  children, never class bodies. Pure bailouts do not cancel native completion
  callbacks or independently scheduled descendant updates. Server requests do
  not share mounted peers or browser comparison state.
- `Activity` omits hidden children on the server; browser retention and effect/ref
  disconnection are separate contracts. Strict probes do not double user actions,
  and Profiler callbacks represent commits rather than render attempts, network
  completion or animation end. No timing performance claim is assigned credit.
- Lazy loaders cache component types rather than mounted state. The existing
  `ComponentType.lazy` does not itself split code. Class cases load functional
  wrappers containing typed classes; module-fetch cases use the existing split
  consumer. The legacy Java `useFormState` alias only accepts local actions;
  progressive Server Function/permalink overloads belong to `useActionState`.
- Server ViewTransition emits native name/class/formatting metadata while browser
  callbacks and instance refs stay inactive. Browser contracts observe actual
  pseudo-element effects and explicitly settle owned animations; awaited `act`
  alone does not finish them.
- Element recognition remains inert: it does not invoke a component, consume a
  stream or start an action. Owner-stack contracts observe supported development
  contexts and restoration, without equating owner chains with DOM ancestry or
  requiring identical Java/native source frames.
- Server form status is non-pending with null data, method and action. Server
  suspension is not a pending form submission. Browser status uses the submitted
  snapshot and nearest logical form; editing/resetting controls must not rewrite
  captured data. Static-markup reset contracts embed parsed controls in a mounted
  React-owned form, without pretending that static markup itself is hydratable.
- Connection and DNS hints have distinct rel/credential identities. Their
  presence is not proof of a network benefit. Resource consumption and actual
  script/module effects are required where those are the shared behavior.
- The pinned browser renderer shares URL-based script resource/preload keys
  between classic and module commands. First-command selection and option
  adoption must match native behavior; contracts do not assume both commands
  create separate scripts. Server resource registries differ and must be tested
  through their actual entry points.
- Initial renderer header budgets can move hints between Link headers and body
  output. All resume APIs reject initial-only header/import-map settings; static
  APIs also reject request-specific renderer nonces. Continuations use genuine
  opaque postponed state, retaining the latest stage's progress and resources.
- Renderer-pair isolation contracts deliberately interrupt one request with
  another using conflicting context, prefixes or resource inputs, then compare
  the affected output against an isolated control. Two unrelated successful
  renders do not satisfy those contracts. Producer/consumer contracts exercise
  actual prelude/state handoff and explicitly hydrate when claiming browser
  identity, events or request-time CSP effects.

Native restrictions were checked against the pinned implementation and primary
documentation: [insertion effects](https://react.dev/reference/react/useInsertionEffect),
[owner stacks](https://react.dev/reference/react/captureOwnerStack),
[debug formatting](https://react.dev/reference/react/useDebugValue),
[synchronous flushing](https://react.dev/reference/react-dom/flushSync) and
[visual transitions](https://react.dev/reference/react/ViewTransition).
The ref and identity review also follows the documented constraints on
[mutable refs](https://react.dev/reference/react/useRef),
[generated IDs](https://react.dev/reference/react/useId) and
[Activity retention](https://react.dev/reference/react/Activity), checked against
the pinned host-ref detachment and reconnection code.
Root/portal review checks [hydration](https://react.dev/reference/react-dom/client/hydrateRoot)
and [static output limits](https://react.dev/reference/react-dom/server/renderToStaticMarkup)
against the pinned server portal rejection, Activity suppression and visual
format-context implementations.
The concurrency review uses the pinned server hook dispatcher and native
deferred lane implementation together with the contracts for
[hook transitions](https://react.dev/reference/react/useTransition),
[standalone transitions](https://react.dev/reference/react/startTransition),
[deferred values](https://react.dev/reference/react/useDeferredValue) and
[Suspense](https://react.dev/reference/react/Suspense).
The optimistic/queue review also checks
[optimistic rebasing](https://react.dev/reference/react/useOptimistic) and
[action-state ordering and rejection](https://react.dev/reference/react/useActionState)
against the pinned queue implementation and public typed form-state adapters.
The resource-read review checks the existing typed overloads and stable-thenable
bridge against [native resource reads](https://react.dev/reference/react/use).
Typed-commit contracts also use the pinned type-collection implementation and
[transition causes](https://react.dev/reference/react/addTransitionType).
The key review follows [state preservation and reset](https://react.dev/learn/preserving-and-resetting-state)
and the [reserved key contract](https://react.dev/warnings/special-props), together
with the existing Java key preparation and typed clone APIs.
Collection and copy contracts also use the existing Java normalization and
creation metadata implementations, [Children traversal](https://react.dev/reference/react/Children),
[Fragment transparency](https://react.dev/reference/react/Fragment) and
[element cloning](https://react.dev/reference/react/cloneElement).
Later native API additions do not expand the frozen feature inventory or the
public JX surface of this campaign.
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

The corrected `f5deffc` delivery attempt passed through step 35, then failed
shard 4 at step 36: existing JX hydration checks for DOM elements, DOM events and
drag delivery exceeded their 20-second deadline. Nothing was pushed. A focused
six-check run reproduced both DOM failures; drag passed. One-worker tracing
passed, but two-worker tracing reproduced both failures with 41.8–41.9 seconds
of synchronous renderer preparation before the first browser operation.

A direct Node probe of the same built JX bundle imported it in 0.21 seconds with
one process and 0.29–0.30 seconds with two processes; rendering the table cases
took 0.06–0.22 seconds. The pinned Playwright loader was retranspiling the already
built 10.7 MB JX and 3.7 MB native server bundles. The conformance configuration
now uses the documented
[build.external option](https://playwright.dev/docs/api/class-testconfig#test-config-build)
for exactly those two generated `.cjs` files. Test sources, assertions, artifact
hash checks, the 20-second deadline, two workers and zero retries remain active.

On the same artifacts, all **six focused checks pass in 7.1 seconds** after that
configuration change. The traced preparation intervals are now 0.25 and 0.39
seconds. This is a local fixture-loading measurement, not application throughput
evidence or new interaction coverage. Reproduce the check with:

```sh
npx playwright test -c tests/conformance/playwright.config.js \
  --grep '(dom-elements:|dom-events:|drag-effects:)' \
  --project=reference-hydrate --project=jx-hydrate --workers=2 --retries=0 --trace=on
```

The failed and passing traces were preserved locally. Earlier diagnostic
attempts that encountered sandbox loopback interception or selected no tests
provide no test evidence. The complete gate passed on `e58d108`: **41 steps in
1,974 seconds**, with eight coherent shards and all 1,416 outcomes accounted for.
That pushed commit contains the 2,112-assessment checkpoint: 193 qualified,
5,585 missing, zero failed and 550 non-applicable pairs. The result tables match;
no new witness was credited. Subsequent assessment checkpoints require their own
complete push verification and must not borrow that commit's execution receipt.

On the same pushed source, [PR Verify passed](https://github.com/lmrrcc/jx/actions/runs/47178364895)
but [push Verify failed](https://github.com/lmrrcc/jx/actions/runs/47178215844)
in the RSC Date consumer with an unexpected end of the compiled JavaScript file.
The provenance fault-injection test rewrote that shared entry while other Node
test workers were importing it. A deterministic shared-byte assertion reproduced
the violation before the fix. The test now copies the entry and its generated
validator/ledger into a private fixture, keeping all other inputs read-only.
It rejects a changed byte at the same file length, verifies the shared entry
remains unchanged and valid, then restores and rechecks the private entry.
All nine focused client/Date checks pass, followed by the configured RSC suite:
**33 normal-React Node checks, 41 server Node checks and 54 browser checks**.
No retries, serialization of the suite or integrity checks were disabled.

The `765538d` local push attempt was interrupted at the user's pause. Its resumed
attempt stopped at runtime-browser startup because the paused run had left its
server listening on port 4373. The process was verified to belong to the isolated
verification worktree and stopped; no assertion was skipped and no push occurred.
The correction and 2,713-assessment checkpoint were subsequently pushed as
`c5c9d24` after **all 41 local Verify steps passed in 1,535 seconds**. Eight
coherent shards account for 1,416 outcomes: 193 qualified, 5,563 missing, zero
failed and 572 non-applicable pairs. All eight evidence-accounting mutants were
killed with passing baseline/restoration and no unusable outcomes. The matching
[push Verify](https://github.com/lmrrcc/jx/actions/runs/47204783505) and
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/47204796204) both subsequently
passed on this exact commit. Later census commits need their own full delivery
receipt.

The next delivery attempt on `b57d036` stopped at step 27: 16 hot-reload tests
passed, but the fast-versus-clean-Maven qualification could not observe the
initial fast worker becoming ready within 180 seconds. The initial Maven build
had succeeded; no fast-versus-clean assertion had run yet. The push published
nothing. Its logs and attached failure context were retained. The same case
then passed in **30.7 seconds**, and the complete hot-reload suite passed all
**17 tests in 6.4 minutes** with traces, unchanged deadlines and zero retries.
The original startup delay was not reproduced or attributed to a confirmed
cause; these diagnostic passes do not constitute a fix or replace the complete
delivery gate on the next commit.

The 3,578-assessment checkpoint was then pushed as `a86b8a5` after **all 41 local
Verify steps passed in 1,091 seconds**, including all 17 hot-reload checks. Eight
coherent shards account for 1,416 outcomes: 193 qualified, 5,535 missing, zero
failed and 600 non-applicable pairs. All eight evidence-accounting mutants were
killed with passing baseline/restoration, zero survivors and zero unusable
outcomes. The matching
[push Verify](https://github.com/lmrrcc/jx/actions/runs/47296396381) and
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/47296403561) both passed on
that exact head. Later assessment checkpoints do not inherit that execution
receipt.

The next local attempt on `0f69490` stopped at the 100-generation hot-reload test,
which waited for the next `jx:hot-update` until its 600-second deadline. The
other 16 hot tests passed and nothing was pushed. The retained page showed
Revision 30, with the Java worker preparing the following generation. The host
power log records system sleep from **09:38:08 to 09:52:33 CET on 4 December**,
an 865-second interval overlapping that test; the development log and generated
site resumed at 09:52:33. This execution cannot distinguish a code regression
from the interrupted host. The isolated case then passed in **1.1 minutes** with
tracing, the original deadline and zero retries. No speculative runtime fix or
timeout increase was introduced; a complete uninterrupted delivery gate remains
required for the next pushed head.

The following attempt on `963f0b0` stopped in runtime-browser verification:
89 checks passed and three simultaneously active checks exceeded their unchanged
20-second deadlines, each reporting about 14.1 minutes. The host power log
records clamshell sleep from **14:15:19 to 14:29:27 CET on 4 December**, an
848-second interruption during those checks. Failure contexts and logs were
preserved and no push occurred. The complete runtime suite then passed all
**92 checks in 17.1 seconds** with tracing, unchanged deadlines and zero retries.
The next full delivery gate requires an uninterrupted host interval; these
standalone diagnostic results do not replace it.

The 5,354-assessment checkpoint was pushed as `24105e3` on 5 December after
**all 41 local Verify steps passed in 1,508 seconds**. Eight coherent shards
account for 1,416 outcomes: 193 qualified, 5,420 missing, zero failed and 715
non-applicable pairs. All eight evidence-accounting mutants were killed with
passing baseline/restoration, zero survivors and zero unusable outcomes. The
matching [push Verify](https://github.com/lmrrcc/jx/actions/runs/47500854727) and
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/47500858151) both passed on
that exact head. Later checkpoints require their own delivery receipt.

The complete 6,328-assessment census was pushed as
`0f861034c766fcb18c652fa789626b0ceeec3b41` after **all 41 local Verify steps passed
in 1,470 seconds**. Its eight coherent shards account for 1,416 outcomes:
**193 qualified, 5,333 missing, zero failed and 802 non-applicable**. The
eight evidence-accounting mutations again pass baseline, assertion detection
and restoration with zero survivors or unusable results. The exact-head
[push Verify](https://github.com/lmrrcc/jx/actions/runs/47507846937) and matching
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/47507850651) both pass,
including all eight shards and both required `framework` aggregators.
[PR105](https://github.com/lmrrcc/jx/pull/105) merged as
`373ac7dbdb50b69f5b7dbcb2638e3d5612e376b9` on 5 December. The merged tree matches
the tested source tree, its work branch was retired and the user's separate
`App.jx` edit remains preserved.

The applicability census is complete. Implement the assessed contracts with independent
native React references, typed Java/.jx consumers, named shared assertions and
relevant mutations, starting with state, Context, stores and effects. Keep the
1,582 / 3,164 / 4,746 / 6,202 qualification checkpoints
and final 98% gate separate from assessment counts. Neither this checkpoint nor
the preceding 193-pair delivery completes R-27 or the broader GA roadmap.
