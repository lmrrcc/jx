# Class configuration absence and the actual React props aggregate

26 November 2026. Source `ee25548` passes all eight differential browser projects,
alongside the live-default case: **16/16 checks in 25.7 seconds**. The selected
reactor passes 192 JVM tests and builds actual TeaVM browser/server consumers.

React documents `createElement(Type, null)` as equivalent to an empty
configuration object. This concerns the element factory argument, not a null
props aggregate passed to a rendered class. The installed React19.3.1 factory
allocates a props object before copying an optional configuration; its undefined
configuration path will also be exercised against the pinned runtime.
[React createElement reference](https://react.dev/reference/react/createElement)

The `class-null-config` differential case uses actual native
`createElement` calls with null, undefined and empty configuration objects.
JX expresses each absence form as the existing typed
`ClassProps.empty(schema)`. No production API or validation is weakened.

Both normal and Pure classes have an empty-schema variant and a defaulted-field
variant. The consumer verifies non-null constructor/derivation inputs, native
defaults from empty input, a nullable field explicitly set to null, equal-props
Pure behavior, queued class state and retained native peer/DOM identity.
Native refs are attached after the original element creation, so they do not
replace the configuration argument under test. Static mode compares initial HTML.

Directly invoking a JavaScript or Java constructor with null outside React
rendering is not the operation being compared. A nullable field remains distinct
from absent configuration and from a null aggregate. Required resolved Java props
stay strict; the equivalent empty-input API already exists.

This is a native-contract proof, not an accepted feature exclusion. ADR0006's
“null initial props” inventory now distinguishes absent element configuration
(proved equivalent through typed empty input) from nullable properties and direct
constructor invocation. No feature/pair denominator, acceptance flag or existing
complete result table changes in this partial run. Full regression and publication
remain pending. The [live-default evidence](class-live-defaults.md) records the
combined command, source boundary and package counts.
