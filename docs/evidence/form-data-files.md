# Typed files in form submissions

R-31 option slice, 25 November 2026. Source `e0f5305`, based on main `6ebfc76`;
the focused consumer and existing-form regressions pass. Combined source `cc929bb`
passes 1,041 full bench and 32 runtime checks; all three scoped mutants are killed
after a passing baseline at `4dcaf41`. Publication gates and Verify remain pending. This delivers the
browser submission/read boundary, not the G0 upload or server-security contract.

## Public contract

`FormData.Value` distinguishes `Text` and `File`. `getValue(name)` returns the
first typed value or null; `getAllValues(name)` and `entries()` return immutable
list snapshots preserving the submission's order and duplicate names. `Entry`
and `Text` reject null and preserve empty names/text. Files are handles; enumerating
a form does not read file bytes.

The existing source API remains available. `get(name)` still returns null when
the first entry is a file, even if later entries with that name are text.
`getAll(name)` filters files and keeps text order; `has(name)` includes files.
Existing custom adapters compile without implementing new methods: the default
typed enumeration explicitly throws `UnsupportedOperationException` instead of
inventing a complete form from text queries.

`FormData.File` exposes name, type, size and last-modified milliseconds. The
browser adapter checks that numeric metadata is a safe exact integer and retains
valid negative timestamps; metadata accessors reject unrepresentable values with
`IllegalStateException`. A generation-owned WeakMap maps each native File to
one Java handle, shared by typed accessors and the action/status views. The
handle retains the browser's immutable file data; releasing application references
releases that ownership. Custom File implementations must honor the documented
immutable-data contract; their handle identity is implementation-defined.

`readBytes(maxBytes)` returns `Promise<byte[]>`. Every successful call creates a
fresh array owned by its caller; modifying it cannot modify the file or another
read. The explicit limit is checked before native I/O and again before allocating
the Java array. Zero permits an empty file. Negative limits or limits above
`FormData.File.MAX_READ_BYTES` throw before reading. Oversize files and native read
failures reject the returned promise. The current **8 MiB ceiling is a JX policy**,
not a native File API restriction; metadata and handles for larger files remain
available.

```java
if (!(data.getValue("attachment") instanceof FormData.File file)) {
    throw new IllegalArgumentException("Choose an attachment");
}
return Async.run(() -> {
    byte[] bytes = Async.await(file.readBytes(1_048_576));
    return file.name() + ": " + bytes.length + " bytes";
});
```

The compiling Java consumer is [FileFormSession](../../tests/conformance/src/main/java/jx/conformance/FileFormSession.java),
used by the [FormFiles.jx](../../tests/conformance/src/main/jx/jx/conformance/cases/FormFiles.jx)
action and its `useFormStatus` child. Ordinary file-handling application logic is
Java; JavaScript in the reference and fault-injection spec is test infrastructure.

## Evidence and scope

The final package passes **51 core tests** (including four new JVM contract
tests), **48 compiler tests** and **15 Maven-plugin tests**. The final browser run
passes **48/48 checks**: this consumer and the existing `form-status`, `form-actions`,
`form-reset`, `action-state` and `combined-action-queue` cases, each in eight
React/JX projects covering client, hydration, static initial HTML and lazy client
loading. It includes the empty-text, negative-timestamp and malformed native-result
assertions. Static mode checks initial HTML; the interactive modes execute file I/O.

The shared spec selects real native Files through Chrome file inputs and proves:

- Ordered mixed text/file entries, duplicate names, the first-file text projection,
  absent values and stable file handle identity across enumeration and pending status.
- Changing the input selection and text while an action is gated does not change
  that submitted payload. `useActionState` and `useFormStatus` remain pending until
  release, then the successful action resets the uncontrolled form.
- Binary values 0/128/255 survive; rereading after mutating a returned array gives
  the original bytes in a new buffer; a second file and an unselected empty-file
  entry are read independently.
- Per-call rejection, invalid limits, a file above 8 MiB with readable metadata,
  and pre-I/O rejection observed through the native read call count.
- Native read rejection, an overlong host result and malformed results (null,
  ordinary object or detached buffer) settle the action within the bounded wait;
  a subsequent successful submission still works. These are explicit browser-I/O fault injections;
  they do not replace React, File selection, FormData or ordinary successful reads.

Source review found another native boundary failure after the initial 8/8 run:
`then(success, failure)` does not route exceptions thrown by its success callback
to that failure callback. A detached buffer could therefore leave the Java promise
pending, while an ordinary object could become an empty array and false success.
The bridge now checks the native ArrayBuffer brand using the intrinsic byteLength
getter (compatible with cross-realm buffers) and catches validation/conversion
errors before invoking completion. Null, ordinary-object and detached-buffer
fault injections now pass their bounded settlement assertions on both implementations.

No interaction-pair or aggregate conformance-table credit is added by this
focused run. The later [combined qualification](react-options-integration.md)
passes the full bench and kills all three curated file regressions: high-bit
corruption, recreated file identity and missing ArrayBuffer brand validation.
The unmodified baseline passes first. Gate, Verify and cross-browser qualification
remain pending. The final successful run uses an unanchored case filter; an earlier
anchored filter selected zero tests and supplies no passing evidence.

Local evidence logs: `/private/tmp/jx-form-data-files-final-build.log` and
`/private/tmp/jx-form-data-files-focused.log`. The reference, server and lazy bench
bundles build; `CheckBaseline`, `CheckAgentSetup` and `git diff --check` pass.

Reproduce from this branch:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/conformance -am package
npm run build:bench
npm run build:bench-server
npm run build:bench-lazy
BENCH_PORT=59193 node_modules/.bin/playwright test -c tests/conformance/playwright.config.js -g '(form-files|form-status|form-actions|form-reset|action-state|combined-action-queue):' --workers=1
```

## Remaining contracts

Whole-file `arrayBuffer` work cannot be canceled through this API. Slicing,
streaming, cancelable reads, multipart HTTP transport, drag-and-drop file access,
object URLs, arbitrary Blob adapters and browser permissions require their own
contracts and evidence. A submitted filename/type is untrusted metadata, not an
authorized filesystem path or validated media type. Backend authentication,
authorization, upload limits, content inspection and storage ownership remain
server responsibilities and are not supplied by this slice.

FormData/File handles and native buffers are generation-local. No checkpoint codec
or serialization across rebuilt TeaVM generations is provided. Applications must
release references when their interaction ends; the fixture owns its pending gate
per mount and settles it during cleanup without executing disposed domain work.

## Primary references

The [WHATWG FormData contract](https://xhr.spec.whatwg.org/#interface-formdata)
defines its ordered entry list and string-or-File values. The
[W3C File API](https://w3c.github.io/FileAPI/#file-section) defines immutable Blob
data and readonly File metadata. The
[Blob.arrayBuffer documentation](https://developer.mozilla.org/en-US/docs/Web/API/Blob/arrayBuffer)
describes the asynchronous native binary read used by the bridge. These sources
describe browser primitives; the bounded Java read policy above is JX's contract.
