# Memoized portal identity after native materialization

26 November 2026. The regression is reproduced against old production at
`1f73610`: all four native React projects pass, while JX client, hydration and
lazy fail because a parent pulse renders children and repeats their layout effects.
Static HTML passes on both sides (**3 failed, 5 passed**, 19.6 seconds).
After source `6c5e03c`, all **8/8 differential projects pass** in 18.2 seconds.

The previous adapter retained the actual native portal returned by React DOM.
The first `NativeTree` implementation instead retained a Java child description
and rebuilt its native children each time the portal description was consumed.
Consequently a portal retained by `Hooks.useMemo` can make its child render again
on an unrelated parent update. The new `memoized-portal` differential case tests
this expectation against the pinned native React runtime.

Each Java portal description now owns one private retained slot. Java prepares
the first native construction in an invocation-owned instruction sequence. The
native materializer calls React DOM after the Java callback unwinds, then stores
only the completed native portal in that slot. Later invocations reuse that same
portal without preparing its children again. Two uses in one pending sequence
share the slot; React still owns two mounted instances and their independent state.
The slot contains no pending plan or callback, and a failed construction does not
publish a value. It belongs to the current TeaVM generation and is not a hot-state
checkpoint or a cross-generation Java object.

The shared regression checks a committed parent pulse without child render or
layout work; a changed context reaching those retained children; the same portal
at two simultaneous React positions with distinct local state; actual DOM node
identity; removal, cleanup and a fresh mount. The Java fixture also invokes a
package-private framework probe that gives native `createPortal` an invalid
container and retries with a valid one, checking the exact error and empty slot
before retry. This probe does not weaken production `DomElement` validation.

The curated `portal-cache-dropped` mutation removes publication to the retained
slot while keeping native portal creation intact. It is registered but unrun.
No full bench, pair count, mutation result or capability result is updated here.

The selected `tests/conformance,tests/runtime-browser` Maven reactor passes
**180 JVM tests** (82 core, 17 React, 7 Elm, 59 compiler, 15 plugin) and builds
the actual TeaVM consumers in 38.505 seconds. The complete runtime browser suite
passes **32/32 checks** in 12.1 seconds, including logical portal root ownership
and independent-generation class-state restoration. Browser, server, lazy and
runtime bundles build. Build logs are `/private/tmp/jx-owner-portal-red-build.log`
and `/private/tmp/jx-owner-portal-green-build.log`. Publication gates, Verify and
the targeted mutant remain pending.

General creator ownership for Java views passed through arbitrary opaque props
remains open in [ADR 0008](../decisions/0008-native-element-materialization.md).
This bounded correction preserves portal identity; it does not implement the
general creation registry or authored call-site source mapping.
