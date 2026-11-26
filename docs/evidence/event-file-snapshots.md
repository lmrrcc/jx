# Files captured from browser events

R-31-02, source `3b7957c`, exposes typed file membership from file inputs, drop events and clipboard
events. The public methods are `EventTarget.files(int maxFiles)` and
`Event.transferFiles(int maxFiles)`. Each application supplies a nonnegative
count budget; an excessive selection fails before file iteration or list
allocation. There is no partial-success or truncation result.

The returned immutable list owns a snapshot of membership and order. Its
`FormData.File` values use the existing generation-owned WeakMap cache: repeated
queries for the same native File return the same Java handle, even across event
sources. Enumeration loads no bytes. The existing explicit `readBytes` contract
retains its 8 MiB whole-file ceiling and per-read budget. These handles retain
native browser data and cannot be transferred through portable hot checkpoints.
The additive interface methods throw `UnsupportedOperationException` in custom
adapters until implemented; they do not fabricate empty supported results.

The implementation uses native `FileList` getters and item access. Input selection
uses `HTMLInputElement.prototype.files` rather than a generic `.files` lookup:
an actual form with a control named `files` exposes that control as `form.files`.
Independent source review found that contract violation; all three interactive
JX mode tests reproduced an illegal native invocation before the getter fix.
The test confirms that the named-property collision exists, then requires empty
snapshots from the non-file form's target and current target.

The new metadata consumer also reproduces the existing TeaVM `Math.rint` problem
at `+/-Number.MAX_SAFE_INTEGER`: three JX interactive runs failed while all four
native modes and JX static HTML passed. The exact native `Number.isSafeInteger`
guard from the independently qualified File boundary fix `41c693c` is backported
as `327dbb8`, without importing Flight, its envelopes, or Date APIs. These are
equivalent fixes and must not be counted as two independent implementations.

The shared Java/JX and ordinary React journey checks:

- Duplicate names with distinct binary contents and immutable ordered lists.
- Stable handles across repeated queries and a shared native File dropped and pasted.
- Later reads after clearing the input or live transfer list.
- Empty and unrelated sources, negative budgets and atomic over-budget failure.
- A real named-control form collision, preserving input selection behavior.
- A native `arrayBuffer` spy proving zero reads during capture and one on request.
- An actual foreign-realm FileList while its originating realm remains alive.
- Exact signed timestamps, high-bit bytes, bounded read rejection and empty reset.

The foreign-realm test initially removed its iframe before reading; even native
React's reference did not complete that dead-realm promise. The corrected fixture
keeps the realm alive through the read and destroys it afterward. This qualifies
cross-realm membership, not reading promises from destroyed execution contexts.

The public behavior follows the [HTML drag data store](https://html.spec.whatwg.org/multipage/dnd.html#dom-datatransfer-files-dev)
and [File API](https://w3c.github.io/FileAPI/#filelist-section). Automated drop/paste
fixtures use native synthetic events and native DataTransfer/File objects; they
do not establish operating-system drag, clipboard permission, or protected-store
behavior. Drag effects, transfer items, directory traversal, upload transport,
file streaming/slicing/cancellation and other browsers remain separate work.
No new feature-pair evidence follows from this fixture alone.

## Qualification

The Java-only `.jx` consumer first fails with mapped original-source diagnostics
for the missing APIs in **12.011 s**. After implementation and the two concrete
boundary corrections above, the final reactor passes **213 JVM tests** (104 core,
17 React, 73 compiler and 19 plugin), plus actual TeaVM browser/lazy compilations,
in **32.441 s**. All **8 focused mode/implementation projects pass in 11.8 s**.
Two independent source reviews found no remaining concrete blocker after the
named-control correction.

The complete run on `3b7957c` passes **1,105 checks, with 223 mode exclusions
across 166 cases, in 4.8 minutes**. Client totals are 164 reference / 163 JX;
hydration 124, static HTML 130 and lazy 135 per side. All **77/6,328** interaction
witnesses on this combined source stack remain unchanged; this slice adds none.
The golden diff adds exactly the `event-files` case, with no previous result
changes. Static mode checks initial HTML, not file I/O. These are local combined
source results; selected publication-chain integration, push gate and Verify
remain pending.

Logs: `/private/tmp/jx-event-files-red.log`,
`/private/tmp/jx-event-files-named-form-red.log`,
`/private/tmp/jx-event-files-timestamp-red.log`,
`/private/tmp/jx-event-files-package.log`,
`/private/tmp/jx-event-files-focused.log`, and
`/private/tmp/jx-event-files-full.log`.

The curated count-budget mutant is registered. Its execution, together with the
existing file-handle identity mutant, will be recorded separately; registration
alone is not a kill result.
