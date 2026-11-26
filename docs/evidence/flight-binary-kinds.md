# Remaining native Flight binary kinds

Source `21f5f25` passes local Java/TeaVM, native React/Flight and Chrome
qualification. This follows the ArrayBuffer and Uint8Array slice and adds eleven
native kinds. It does not claim completion of R-30 or acceptance on `main`.

The explicit BinaryValue kind and slot metadata now cover these additional kinds
handled by the pinned Flight runtime: Int8Array, Uint8ClampedArray, Int16Array,
Uint16Array, Int32Array, Uint32Array, Float32Array, Float64Array, BigInt64Array,
BigUint64Array and DataView. Preserve their exact raw bytes and native kind;
floating-point or 64-bit integer payloads must never round-trip through Number
conversion. Java byte-array factories require aligned lengths for typed arrays.
DataView exposes its declared byte span, including a nonzero native offset.
The previous enum order and wire tags are unchanged. The new tags identify exact
kinds, so a valid Uint8Array still fails admission to an Int8Array slot.

## Actual evidence

`./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/rsc-proof/server,tests/rsc-proof/client -am package`
passes 185 JVM tests (89 core, 4 React, 66 compiler, 26 Maven plugin) and both
independent TeaVM entries in 19.637 seconds. `npm run test:rsc` passes all 74 Node
tests (33 ordinary React, 41 server-conditioned) and 54 Chrome checks in 26.5
seconds. These are execution receipts, not performance claims. No build or
browser check failed in this slice's qualification run.

Three new Node tests and two new Chrome checks prove the additional contract:

- The pinned native Flight oracle retains each native kind, exact raw bits for
  negative zero/NaN/infinities, signed/unsigned 64-bit endpoints, DataView offsets
  and repeated object aliases.
- The actual Java sender and normal React SSR receiver match native React for
  empty and nonempty spans, special float/integer bits, native identities and
  fresh Java copies. Writes touch only the declared span; prefix/suffix bytes in
  a larger backing buffer remain unchanged. Factories reject unaligned lengths.
- Metadata, wrong kinds, Proxy/detached handles and oversized spans fail before
  the shared data decoder; own byte-length getters are not invoked. A DataView
  rejected after a resize recovers its original Java handle when its backing
  becomes valid again, then rejects after detach.
- The Java-only `.jx` consumer receives 22 declared slots from an independently
  compiled server: eleven values and their aliases. Both browser sides mutate
  each span and rerender the same Flight props, retaining bytes and identities.

The consumer is [BinaryKindsViewer.jx](../../tests/rsc-proof/client/src/main/jx/jx/fixture/rsc/client/BinaryKindsViewer.jx),
with shared [BinaryKindsProps](../../tests/rsc-proof/contract/src/main/java/jx/fixture/rsc/BinaryKindsProps.java),
[native oracle](../../tests/rsc-proof/binary-kinds-native.test.js),
[adapter checks](../../tests/rsc-proof/binary-kinds.test.js) and
[browser journey](../../tests/rsc-proof/tests/binary-kinds.spec.js).

Local logs are `/private/tmp/jx-flight-binary-kinds-build.log` and
`/private/tmp/jx-flight-binary-kinds-results.log`. Integration, scoped mutations,
the complete push gate and Verify remain pending. No conformance pair credit is
added. An independent source review found no concrete blocker; it is separate
from these execution results.

## Remaining scope

The public operations remain byte-span operations. This is not a claim to expose
every JavaScript TypedArray/DataView convenience method, resize API or shared
memory operation. Native aliases and mutations must remain observable, while
the original relationship between independently transported backing buffers and
views is not reconstructed. Existing post-allocation limits and retention bounds
remain in force. Other native values, nullable fields and collection graphs are
still in scope and require their own typed contracts and actual proofs.
