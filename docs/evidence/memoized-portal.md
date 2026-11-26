# Memoized portal identity after native materialization

Status: source prepared on 26 November 2026; reproduction, compilation and browser
qualification have not run. This is a proposed correction to the native element
materialization candidate, not accepted parity evidence.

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

General creator ownership for Java views passed through arbitrary opaque props
remains open in [ADR 0008](../decisions/0008-native-element-materialization.md).
This bounded correction preserves portal identity; it does not implement the
general creation registry or authored call-site source mapping.
