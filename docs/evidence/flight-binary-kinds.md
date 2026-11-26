# Remaining native Flight binary kinds

The actual pinned native Flight oracle passes for eleven additional kinds,
including exact NaN/negative-zero/infinity bits, signed/unsigned 64-bit endpoints,
DataView offsets and repeated aliases. Java/TeaVM and browser qualification remain
pending. This follows the locally qualified ArrayBuffer and Uint8Array slice;
it does not claim completion of R-30.

Extend the explicit BinaryValue kind and slot metadata to the remaining kinds
handled by the pinned Flight runtime: Int8Array, Uint8ClampedArray, Int16Array,
Uint16Array, Int32Array, Uint32Array, Float32Array, Float64Array, BigInt64Array,
BigUint64Array and DataView. Preserve their exact raw bytes and native kind;
floating-point or 64-bit integer payloads must never round-trip through Number
conversion. Java byte-array factories require aligned lengths for typed arrays.
DataView exposes its declared byte span, including a nonzero native offset.

The public operations remain byte-span operations. This is not a claim to expose
every JavaScript TypedArray/DataView convenience method, resize API or shared
memory operation. Native aliases and mutations must remain observable, while
the original relationship between independently transported backing buffers and
views is not reconstructed. Existing post-allocation limits and retention bounds
remain in force. Other native values, nullable fields and collection graphs are
still in scope and require their own typed contracts and actual proofs.
