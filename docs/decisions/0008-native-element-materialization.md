# Native element materialization after Java rendering

Status: implemented locally at `d2c7497`, partial qualification. Direct-owner
diagnostics pass; general creation ownership and authored locations remain open.
See [execution evidence](../evidence/native-element-materialization.md).

## Problem

React's development owner stacks record the JavaScript call chain when an element
is created. The pinned React runtime captures ten frames. Recursive conversion of
a Java `View` can use those frames before React's component invocation is reached,
so an ordinary Java parent disappears from `captureOwnerStack()`. Source maps do
not restore frames which were never captured. See the
[reproduction](../evidence/owner-stack-investigation.md).

## Decision

Separate Java view preparation from native element construction inside a React
component callback. Java prepares an ordered, private instruction sequence and
returns. The same native component function then materializes that sequence using
React's public `createElement`, `cloneElement` and portal APIs. No component is
called manually and no extra component or fragment boundary is introduced.

The private sequence has explicit operations for an existing native value,
element creation, element copying, arrays of children and portals. References
point only to earlier instructions. Element children and a Suspense fallback have
separate declared positions; arbitrary user props are never traversed as plans.
Class input and clone overrides retain their existing two-phase resolution.
Preparation never reads React's private fields or changes global stack behavior.

Each invocation owns its sequence. It cannot escape into component props or a
cache, and it is discarded after materialization or failure. Context, descriptor,
ref and callback caches retain their current ownership. Native materialization
runs synchronously before the component returns to React. Rendering failures
therefore still abort that render; registered effects do not run for an aborted
render. React owns scheduling and committed state throughout.

Public `React.element` continues to return an actual native element immediately.
An explicit interoperability call made deep inside Java may therefore still have
its original creation stack. This must remain a documented distinction rather
than leaking an instruction token through that public boundary.

## Acceptance and limits

The first proof must reproduce the existing empty Java-owner stack, retain real
parent names in shallow and deeply nested authored trees, and preserve the
difference between an element's creator and a component forwarding its children.
It must cover functional and class parents, exported/foreign components, keyed
identity, refs, context, native defaults, errors, Suspense and server rendering.
Production bundles must still return no owner stack. Existing runtime and hot
checkpoint tests must pass without extra mounts, hooks or reconciliation nodes.

Names alone do not complete the diagnostics milestone. Generated call-site
locations must also be mapped to the authored Java/`.jx` source using supported
compiler/source-map facilities. A generic materializer location is not an authored
source location. R-29-04 and R-31 stay open until that remaining attribution is
implemented and verified; no compatibility reduction is accepted by this ADR.

The initial implementation candidate covers direct Java functional/class creation,
deep DOM descriptions and exported components. Forwarded Java `View` values still
require a separate creation-ownership design: materializing a description later
does not by itself record where the application originally constructed it. That
gap must have an explicit differential regression and cannot be hidden by adding
a forwarding component's name to a fabricated stack.

The [creation-ownership follow-up plan](../native-view-creation-plan.md) records
construction, clone provenance, hot subtree binding and acceptance criteria.
The ordinary runtime SPI and native identity cache now have
[focused evidence](../evidence/forwarded-view-creation.md); recursive hot binding
and authored call sites remain unfinished. This does not establish full R-29 parity.
