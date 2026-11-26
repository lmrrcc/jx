# Java-only native File creation (source, qualification pending)

`React.file(byte[], name, type, lastModified)` creates a current-generation native
File without JavaScript authoring or a native object at the application boundary.
It validates byte/metadata bounds and signed safe-integer milliseconds before
conversion, copies the Java array synchronously and uses the native File
constructor. This does not open a local path or authorize an upload.

The [File API constructor](https://w3c.github.io/FileAPI/#file-constructor)
normalizes filename USV strings and MIME type. The contract preserves that native
behavior rather than promising identical input and output text. JavaFiles and its
independent native React reference exercise lone surrogates, uppercase and invalid
MIME, negative exact timestamps, empty/binary data, mutation of the original array
after construction and fresh bounded reads. JVM execution is not claimed: this
adapter needs a browser or a host providing the native File constructor.

The bound is 8 MiB per file, 1024 UTF-16 filename units and 256 MIME units.
Streaming creation/reads, larger payload policy and cancellation are separate
open capabilities. This API does not change the FileSlot transport bound or
its post-Flight-allocation receiver limit. R-30 remains partial; no parity or
interaction credit is awarded for the presence of this overload.

Source tests, real TeaVM and Chrome qualification are pending.
