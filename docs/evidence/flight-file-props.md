# R-30-04c2b4: explicit typed File props (locally qualified)

## Native boundary observed first

`tests/rsc-proof/file-native.test.js` starts actual server-conditioned React in a
separate process, serializes a native File through Flight, and decodes it with the
normal React client. The four bytes `0,255,128,65` and MIME type survive, while the
received value is a Blob: filename and last-modified timestamp are absent. Sending
those two values as ordinary explicit props preserves them. This Node test passed
before any JX File-slot implementation. It does not yet establish browser support.

The pinned server implementation's `serializeBlob` transports type and chunks;
the client constructs a Blob. The adapter must not claim that native Flight
implicitly preserves File metadata.

## Selected contract

Reuse the existing `FormData.File` typed immutable handle and bounded asynchronous
byte reader. The four source/contract-test files from `e0f5305` are a separate
prerequisite, without copying its conformance claims or creating another File type.

The schema-owned `FileSlot<P>` carries a native Blob plus explicit bounded
filename and safe-integer timestamp. It declares an exact maximum byte count,
validated before sender serialization and again before receiver adaptation. The
receiver reconstructs a native File with those explicit metadata and reuses a
stable Java handle for that exact wire value in its current TeaVM generation.
The handle is not portable checkpoint data. Explicit `React.file(JSObject)`
interop admits only a genuine native File; arbitrary custom Java File adapters
cannot be silently cast into native values.

Whole-file reads stay bounded by the existing File API. Receiver checks occur
after Flight has decoded the Blob and therefore are not a hard wire allocation
budget; host transport byte/deadline limits remain necessary. Metadata is
untrusted text, never filesystem authority or content-type validation.

The independent React reference uses the same explicit metadata envelope,
with separate tests showing the underlying native Blob behavior. Real
Java/Chrome evidence includes binary/empty/non-null-policy results, read limits,
stable handle identity, fresh returned byte arrays, malformed metadata/accessors
and exclusion of server-only code. Upload/server-function policy, arbitrary
Blob graphs, streaming reads and rolling protocol compatibility remain open.

Source `dd6f177`, schema declaration `6b405ac` and fixture correction `3e71461`
add the shared JAR contract, independently compiled Java server and client, four
browser checks, three native boundary checks and the native Flight probe.
Read-only production and fixture reviews found no concrete blocker.

Local qualification on 26 November 2026:

- Maven package: 176 JVM checks (82 core, 2 React, 66 compiler, 26 plugin), zero
  failures; real independent TeaVM entries built. The build took 1m30s;
  `/private/tmp/jx-flight-file-build.log` records the execution.
- `npm run test:rsc`: 52 Node checks (18 normal-React, 34 server-conditioned)
  and all 18 Chrome checks pass, including four new File checks. Chrome completed
  in 12.3s. Server code and source-map exclusion still passes.
- Initial browser execution failed all four new checks on both reference and
  JX: the proof host cloned a deferred Flight node before its Blob had completed.
  Public `React.Children.map` now resolves/traverses it before cloning. No lazy
  internals or production bridge workaround was introduced. The final full run
  includes the existing Promise adapter-identity and request-cancellation checks.
- The sender rejection assertion was also corrected to invoke actual React
  rendering, where the deferred export performs encoding. It does not assume
  eager encoding during Java view description construction.

R-30 remains partial. Integration, targeted mutation, push gate and Verify are
pending; no existing parity, interaction credit or exclusion decision changes.

Follow-up correction `41c693c` (equivalent to isolated `1e4864b`) is required
before publication. The Java-only factory probe found that TeaVM's implementation
of `Math.rint` rounds the exact values ±(2^53−1) outside their original integers.
`BrowserFiles` now validates with native `Number.isSafeInteger` before converting
to Java long. The original timestamp-123 proof did not establish the extremes.
The correction passed the factory integration's 176 JVM, 54 Node and 22 Chrome
checks; a focused File props rerun passed all three Node checks after adding
native/JX SSR comparisons at both extremes. No general TeaVM math repair is claimed.

`React.file(JSObject)` is explicit host interop, not a Java-only constructor from
bytes. User-selected files already have the `Forms` path. A typed Java factory
for programmatically creating files from owned bytes and metadata remains a
separate follow-up; this fixture's host-created File does not qualify that API.
