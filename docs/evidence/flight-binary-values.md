# Native Flight binary spans

Source design; qualification pending. R-30 remains partial.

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

Acceptance requires actual server Java factories, Flight transport, independent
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
