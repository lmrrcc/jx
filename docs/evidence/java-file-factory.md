# Java-only native File creation (locally qualified)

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

Source `6557c5b` adds the overload and real Java-only browser consumer. The
initial native execution found two errors, retained in
`/private/tmp/jx-java-file-factory-red.log`:

- TeaVM 0.16 translates `Math.rint` through a rounded long conversion that
  changes ±(2^53−1). Native File preserves those integers, but the old metadata
  accessor rejected them. Correction `1e4864b` uses `Number.isSafeInteger` at
  this native boundary and also adds a direct FileSlot regression. It is a
  prerequisite for the earlier FileSlot slice, not a general TeaVM math fix.
- The generated JavaScript accessed `contents.data` before an ignored
  `requireNonNull` result. Correction `914023b` uses the validated return values;
  the observable failure now remains the declared Java null-input error.

Final local qualification on 26 November 2026:

- Maven package passes 176 JVM checks (82 core, 2 React, 66 compiler, 26 plugin)
  and independent real TeaVM bundles in 20.003s; log
  `/private/tmp/jx-java-file-factory-green-build.log`.
- `npm run test:rsc` passes 54 Node (20 normal-React, 34 server-conditioned)
  and 22 Chrome checks, including two new factory Node and four new factory
  browser checks; Chrome completed in 13.3s. The native control and actual
  Java/TeaVM browser agree on normalization, empty/binary contents and exact
  negative timestamps. Node additionally creates the full 8 MiB allowed size
  and rejects one byte more, oversize metadata, nulls and unsafe timestamps.
- A subsequent narrow FileSlot Node run passes all three checks with native/JX
  SSR comparisons at both safe-integer extremes. Byte reads happen after browser
  clicks; the original Java array is changed after construction and the first
  returned byte array is changed before a second read.
- Source review found no concrete blocker. No new interaction-pair credit,
  full integration gate, mutation campaign or Verify result is claimed.
