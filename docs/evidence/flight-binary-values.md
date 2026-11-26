# Native Flight binary spans

Source `bfd95d9` is locally qualified on 26 November 2026. Main integration,
scoped mutation, the full push gate and Verify remain pending. R-30 stays partial.

The first slice covers native `ArrayBuffer` and `Uint8Array` through a declared
`BinarySlot`, with an explicit kind and a byte ceiling. `BinaryValue` retains the
identity of the received native object and exposes only its byte span. Java-only
factories copy the author's bytes immediately; reads return new owned copies.
Native aliases observe deliberate handler/effect mutations. Handles are local to
one JavaScript generation and are not checkpoints.

The actual React Flight oracle preserves repeated object aliases, but does not
preserve the original relationship between a view and its backing buffer. The
Node decoder can place a received view inside a pooled transport buffer. JX must
therefore neither expose unrelated backing bytes nor invent a shared backing
relationship between independently decoded values. Only the declared view span
is readable or writable through this API. Retaining that view can retain a larger
backing buffer; the span ceiling is not a retained-memory quota.

The proof uses actual server Java factories, Flight transport, independent
client TeaVM and native React controls: exact unsigned bytes, repeated aliases,
distinct equal objects, span-limited mutation, copied input/output, stable hook
identity and explicit rejection of incorrect kinds, accessors, detached buffers
and exceeded limits before the shared data codec. Receiver limits apply after
Flight allocation; the host still needs a separate transport budget. Other typed
arrays, DataView and cross-request aliases remain unimplemented and in scope for
later slices; no blanket binary or React parity is claimed.

The public [React serializable-value contract](https://react.dev/reference/rsc/use-client#serializable-types-returned-by-server-components)
lists typed arrays and ArrayBuffer. Native brand/span validation follows the
[ECMAScript typed-array intrinsics](https://tc39.es/ecma262/multipage/structured-data.html#sec-%typedarray%.prototype.values),
including a resized fixed view becoming out of bounds even though its length
getter reports zero. A real empty length-tracking view remains valid. The native
oracle's original backing alias and offset are deliberately not treated as a
portable Flight guarantee.

## Consumer and validation

The shared [BinaryProps](../../tests/rsc-proof/contract/src/main/java/jx/fixture/rsc/BinaryProps.java)
JAR declares three Uint8Array slots and one ArrayBuffer slot. Its generated binding
feeds [BinaryViewer.jx](../../tests/rsc-proof/client/src/main/jx/jx/fixture/rsc/client/BinaryViewer.jx).
The server and browser both construct binary values with ordinary Java byte arrays;
the independent reference uses native React and native binary values. Mutating the
author's input after construction cannot change the created binary value.

- Maven package: 185 JVM tests (89 core, 4 React, 66 compiler, 26 Maven) and
  independent server/client TeaVM entries passed in 24.568 seconds. The final
  client-only probe adjustment and the same JVM tests passed in 15.374 seconds.
- `npm run test:rsc`: 71 Node tests (31 normal React, 40 server-conditioned) and
  52 Chrome checks passed; Chrome took 26.3 seconds.
- Four new Node tests cover the actual native Flight alias/span contract, normal
  React SSR of both Java sender/receiver and the reference, native brand and bounds
  before the data codec, zero getter calls, detached cached handles and resized
  fixed views. Restoration compares against a Java handle captured before shrink;
  a fresh view over the same backing remains a distinct identity.
- Two new Chrome checks run the complete native React/JX journey through Flight:
  repeated aliases, distinct equal objects, local Java factory copying, fresh
  output copies, span-only mutation, unchanged independent values and stable
  identity/memo through repeated props adaptation.
- CheckAgentSetup, CheckBaseline, PrePush --check and diff --check pass: 69
  documents, 347 local links, 80 capability rows and the inherited 16-step gate
  definition. These structural checks are not a completed push gate.

The first normal-React Node run passed 30 of 31 tests. Its remaining error was
`retained is not a function`: the test's JSFunctor had been widened to JSObject
without native conversion. A typed JSBody argument fixes that test boundary;
production admission/identity code was unchanged. The final suite passes.

No mutation campaign or new feature-pair credit is claimed. Other typed arrays,
DataView, nullable binary fields, general collection graphs and production
transport/deployment remain open. The Node resize probe does not establish
compatibility with every browser or every future resizable-buffer operation.
