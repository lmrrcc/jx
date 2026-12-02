# Shared editor development evidence

Local candidate, 2 December 2026, macOS ARM64, Java 25.0.4.1, Node 26.3.0 and
Chrome 158. The [protocol decision](../decisions/0013-shared-editor-preview.md)
defines ownership, bounds, revisions and trust. This is implementation evidence;
it does not establish marketplace publication or platform-wide qualification.

The JVM checks exercise the real private HTTP service and Java client: competing
owners, stale revisions and document versions, lease expiry, descriptor ownership,
bounded payloads, path rejection, Origin/Host authentication and disposal. Maven
project discovery chooses the declared Spring coordinator without executing a
wrapper. Compiler tests compile unsaved ordinary Java and JX together, including
a Java helper whose unsaved return type differs from the saved file. Errors map
to the original UTF-16 span and no authored source changes. A JSON-RPC test
checks the actual LSP wire format, workspace containment and secret-free replies.

The real-browser editor test in `npm run test:hot` passed in 11.4 seconds. It
submits Java, JX and CSS as one unsaved batch to persistent javac/TeaVM/esbuild,
retains the React counter, maps a Java type error, keeps the last good UI, replaces
superseded work with the newest revision, rejects stale versions and escaping
paths, and restores the latest saved files on release. A new Java helper remains
absent from disk. The log contains one Maven bootstrap and no fallback.

The generated Spring browser proof also passes (1.3 minutes for its browser
journey). With valid saved files and an invalid unsaved frontend buffer, a
contract change fails PREPARE and keeps the old client/backend usable. Repairing
only the editor buffer retries the coordinated build, preserves the form draft
and calls the new endpoint without saving that buffer. The check waits for the
browser's hot-commit event before exercising the new client; root publication
alone is not evidence that the browser has applied it. Shutdown and unexpected
backend death still dispose owned processes.

The installed VSIX suite passed on VS Code 1.138.0 with Red Hat Java 1.58.0.
It uses an actual shared service/compiler process and native editor documents to
prove explicit unsaved preview, revision-matched Java diagnostics, correction and
release without saving. Existing native Java completion, references, rename,
development tasks and restricted-workspace checks still pass. The first run
exposed LSP4J's numeric serialization of SDK enums; the LSP boundary now has
explicit string DTOs and a JSON-RPC regression.

IntelliJ's full `test buildPlugin verifyPlugin` command passed on IDEA
2026.1.3 (`IU-261.25134.95`). Native document tests verify preview ownership,
stale-result rejection and release alongside existing Java editing and process
lifecycle tests. Plugin Verifier reports compatible, no internal API usages,
21 deprecated and 24 experimental API usages. These remain compatibility limits
on the pinned IDE build, including its project-trust and LSP APIs.

TurboJ's adapter is developed in a separate `feat/jx-development-service`
worktree based on `d5af8ed`; the original TurboJ working tree is untouched.
Its focused Swing test uses the same private service, captures native document
versions on the EDT, rejects obsolete diagnostics and releases without saving.
The native `JxDevelopmentSmoke` window check also passes: passive file opening,
cancelled/accepted trust, actual unsaved JX buffers, coordinator selection, save
before explicit Start, cancellation before launch and owned-process shutdown.
That check substitutes a controlled process at the Maven execution boundary;
JX's browser tests establish actual compilation. TurboJ's 382 app tests found one
new shortcut collision; after allocating unused sequences, the complete
26-module test/package reactor passed, including 380 app passes and two existing
skips. Its live registry audit resolves all 316 commands with zero unreachable
bindings. Candidate `607cd5d` was merged through
[TurboJ PR #1](https://github.com/turboj-dev/turboj/pull/1) as `d1bc232` after
Linux, macOS Intel and website CI passed. Its feature branch was deleted; the
original dirty TurboJ working tree remains untouched. CI builds the shared
SDK from immutable public JX commit `0298a7058ff1d53a643accda437b298980b3511a`;
this source bootstrap does not claim public Maven availability. TurboJ's new
preview commands do not add native Java completion/refactoring inside mixed
JX markup, mixed-language highlighting or browser debugging.

No unsaved-preview latency budget or 100-update memory result is claimed here.
The existing saved-source qualification remains authoritative for its measured
Counter/Todo/100-component profiles. Windows, remote editors, other IDEA builds
and other VS Code Java-extension versions need independent qualification.
