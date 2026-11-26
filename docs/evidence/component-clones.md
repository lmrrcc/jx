# Typed component description copies

## Selected publication preparation

The clone source is selected above the prepared ABI/G0/editor/scalar stack in
`6e35dde`, preserving the accepted main/defaultProps APIs. This preparation has
not run a new package, browser suite or gate. The current `Views.java`, its JVM
contract test and the differential consumer/reference/spec are byte-identical to
the mutation-qualified `cc929bb` versions. The selected full matrix and final
gate/Verify remain required; historical totals below are not current-main totals.

Both clone mutants (`component-clone-props-ignored` and
`component-clone-ref-lost`) were killed by `component-clones` after the passing
baseline at `e296d4a`, production `cc929bb`. Their quota is two of that eight-mutant
campaign: zero survivors or unusable mutants. The preserved log is
`/private/tmp/jx-react-options-mutations-first.log`, scratch suffix
`3306759765052529558`; this is existing evidence, not a rerun on the selected branch.

## Historical qualification

R-31 implementation work, 25 November 2026. Source `32f0349` passes package
checks (59 core, 10 React, 54 compiler and 15 Maven tests, including three new JVM
contracts), the eight focused React/JX mode checks, and the complete bench:
**951 passed, 217 skipped, 146 cases**. Client mode passes 144 reference / 143 JX,
hydration 105, static HTML 111 and lazy mode 116 per side. The two new witnesses
raise complete interaction evidence to **64/6328 pairs**, with 6264 active pairs
still open. The later two-mutant result is recorded above; publication remains pending.

`Views.componentView` retains the props type of a functional or class component
description. Existing `Views.component` methods retain their original `View`
return descriptor, avoiding a binary break. New `Views.cloneElement` overloads
accept these typed descriptions and a pure props updater. The updater runs once
at description construction, not when React invokes a component. A null updater
preserves the original props object; a returned null is permitted for functional
props and rejected by the existing non-null class props schema. Exceptions remain
original, and description construction never renders or creates a class peer.

```java
var original = Views.componentView(Counter.JX, new Counter.Props(0, "before"), "counter");
var changed = Views.cloneElement(original, props -> new Counter.Props(props.initial(), "after"));
```

The descriptor and key are retained unless a non-null replacement key is supplied
through `cloneElementWithKey` for a functional component or the explicit
four-argument class overload. The separate functional method name avoids overload
ambiguity with the existing DOM varargs method when both override arguments are null.
A changed key remounts through React. A null replacement key means no override;
the Java string `"null"` remains a literal key, not a nullable argument convention.
Class copies retain the original ref in the two-argument overload. The explicit
four-argument overload replaces it, including null to remove it; React owns
attachment/detachment at commit. Functional refs and children remain fields of
the typed props value, so the updater explicitly retains or replaces them. No
reflection, untyped property map or eager default-prop substitution is introduced.

The consumer constructs typed Java descriptions and inserts them in `.jx` markup.
Markup lowering and editor projections are unchanged. A value already widened
to `View` does not regain its unknown props type: the DOM overload still accepts
only DOM descriptions. Generic opaque/native elements, fragment/provider copying
and inferred typed cloning directly from a markup expression remain separate
work; this slice does not claim an unrestricted dynamic clone API or complete
IDE support for inferred markup types.

The differential case compares ordinary React `cloneElement` against
Java functional and native class descriptions. It covers retained local state and
actual DOM nodes across prop/child changes, unmodified original descriptions,
preserved/replaced keys, refs transferred to another holder or explicitly removed,
and a retained class peer until a key changes. Named pair assertions cover
`cloneElement` with `useState` and with actual `createRef`; both pass in all three
declared interactive modes. Static HTML compares the initial output separately.
The full run changes only one case row and these two witness rows; all previous
results remain green. Logs are `/private/tmp/jx-component-clones-build.log`,
`/private/tmp/jx-component-clones-focused.log` and
`/private/tmp/jx-component-clones-bench.log`. Package time was 30.176 seconds,
focused browser checks 11.2 seconds and the full suite 3.7 minutes; these are
validation timings, not framework performance claims.

The reference follows React's documented [cloneElement contract](https://react.dev/reference/react/cloneElement):
copies preserve type, retain unchanged props/key/ref and leave the original
element untouched. Java's checked props updater is the explicit equivalent of
an override object; native React still owns reconciliation and ref commit timing.
