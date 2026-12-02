# R-28-02b: native class editing

This qualification uses the real native Java engines with the shared
`tooling/test-fixtures/classes` consumer. It extends the compiler authoring proof;
it does not establish complete Java IDE parity. R-28-02b remains partial.

## Consumer and boundaries

`EditorClass.jx` declares a native class with typed `Context`/`Supplier`, derived
state, nullable aggregate state and `Presence` fields. It uses generated
`statePatch()` setters, lifecycle parameters, record accessors and typed events.
`ClassScreen.jx` refers to it in paired tags; `ClassUsage.java` calls a method and
refers to the class as an ordinary Java type. String values and markup text also
contain the class name, so rename must distinguish references from text.

The IntelliJ tests use the actual core classes and Java PSI with the shared LSP
stopped. This prevents LSP completion or diagnostics from standing in for native
Java capabilities. The VS Code tests install the built VSIX in an isolated
profile, import a real Maven application with Red Hat Java, and preserve the
generated Java bytes on disk while editing owned JDT working copies.

## Defects and corrections

The first IntelliJ run failed in native annotation gutter construction:
`LineMarkerInfo.createElementRef` compared an injected Java offset of
`3111..3120` against the shorter `.jx` document (1575 characters), before the
injected-to-host mapping. Replacing generated class implementation bodies with
signatures was tested as an alternative. It did not solve the general defect:
an authored method after expanded markup still produced offset `1699..1705`
against a 1629-character host. That compiler prototype was discarded.

The adapter sets the public SDK flag
`InjectionUtils.setCollectLineMarkersForInjectedFiles(host, false)` when the
host PSI file is created. Setting it during injection is too late for the first
daemon pass. This disables injected Java gutters for the file. Native Java
inspections and quick fixes use a different setting and remain enabled; tests
execute a real String-equality inspection quick fix and Add Import on the authored
source. The host JX Run marker also remains enabled.

The relevant primary implementations are
[LineMarkerInfo](https://github.com/JetBrains/intellij-community/blob/master/platform/lang-api/src/com/intellij/codeInsight/daemon/LineMarkerInfo.java)
and [LineMarkersPass](https://github.com/JetBrains/intellij-community/blob/master/platform/lang-impl/src/com/intellij/codeInsight/daemon/impl/LineMarkersPass.java).
The public flag and its separate inspection key were also checked against the
installed `IU-261.25134.95` SDK; moving upstream source is not a claim of support
for later IDE builds.

VS Code previously rejected class rename when JDT also renamed generated class
references. The adapter now asks JDT to identify an owned top-level `IType` (or
its constructor) and combines its Java edits with compiler-resolved opening and
closing tag spans. Only exact name substitutions wholly inside a synthetic
segment may be discarded for that proven type; arbitrary edits across generated
boundaries remain rejected. The authored file, constructors, self types, tags and
open ordinary Java references are changed together. The editor's bulk-edit order
requires moving the file before applying its text edits to the new URI.

The real JDT rename returned conflicting edits for a same-package Java class in
another source root. The bridge now checks `IJavaProject.findType` and its owned
working copies before returning a structural target. Empty native edits cannot
be turned into tag/file changes either. Missing, unresolved or incomplete tag
projections, changed snapshots, cancellation, unsupported resource edits and
cross-module JX targets fail before a WorkspaceEdit is published. Snapshot checks
also run after the asynchronous protocol-to-editor conversion. The internal JDT
bundle is version 0.2.1 so an existing workspace registers the added command.

## Verification

Recorded on 2026-11-26, macOS ARM64, Java 25, on the selected class-authoring/ABI2
stack `bd5c9a6` plus the already published editor/parser prerequisites.

| Boundary | Result |
| --- | --- |
| Scoped Maven reactor | 193 tests: 84 core, 80 compiler, 17 plugin, 12 language server |
| IntelliJ native SDK | 105 passed, including 9 class-specific tests |
| IntelliJ package | ZIP built; Plugin Verifier 1.411 compatible with `IU-261.25134.95`, 15 deprecated and 18 experimental usages, no internal API usage |
| Installed VSIX trusted profile | Passed functional/class editing and actual Maven Start/Stop/restart |
| Restricted profile | Passed separately after shortening the macOS IPC path; Java and Maven remain stopped |
| Separate native JDT probe | Passed real type selection/collision checks, main/test visibility, completion/navigation/rename/diagnostics, owned working-copy release and absence of disk mirrors |

The trusted editor process exited successfully. Its following restricted launch
initially failed before tests because the macOS IPC path exceeded 103 bytes; the
harness path was shortened and only that preserved profile boundary was rerun.
The first native-probe attempt remained in approval and was interrupted without
a process. The later explicit `--native` run completed successfully. These are
separate successful phases, not a claim that the earlier combined command exited
successfully.

Reproduction commands (from the repository root except where noted):

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl jx-language-server,jx-maven-plugin -am install
# tooling/intellij
./gradlew --no-daemon '-PideaLocalPath=/Applications/IntelliJ IDEA.app' \
  test buildPlugin verifyPlugin
# tooling/vscode
npm run package
npm test -- --vscode '/Applications/Visual Studio Code.app/Contents/MacOS/Code'
# Resume only a restricted check after the trusted workspace/package exists:
npm test -- --restricted-only --vscode '/Applications/Visual Studio Code.app/Contents/MacOS/Code'
# Independent JDT command/working-copy checks, with no Maven application build:
npm test -- --native --vscode '/Applications/Visual Studio Code.app/Contents/MacOS/Code'
```

The class-only installed VSIX run accepts `--classes`; the complete run also
checks the existing functional editing, actual Maven Start/Stop/restart and
restricted-workspace behavior. Neither package alone proves those operations.

## Remaining work

On 2 December 2026 the five retained editor commits (native classes, field
insertion, method gutters, JX inheritors and incremental hierarchy maintenance)
were integrated with the shared development service. The installed VSIX suite
passed native functional/class editing, structural rename, unsaved preview,
real Maven development tasks and restricted-workspace checks. The initial SDK
run could not resolve newly built core classes: the test library directory had
not been refreshed and indexed before the first native query. The shared test
setup now refreshes the actual reactor output, waits for native indexing and
asserts that the compiled `jx.ClassComponent` is resolvable. All nine class
tests then passed, followed by all 153 SDK tests and `buildPlugin verifyPlugin`
in 2 minutes 45 seconds. This correction changes test initialization, not Java
resolution or the supported authoring contract. The integration logs are
`/private/tmp/jx-consolidated-intellij-3.log` and
`/private/tmp/jx-consolidated-vscode-test.log`.

- Automatic injected Java gutter collection remains disabled. The subsequent
  [method gutter follow-up](native-java-gutters.md) restores authored method
  override/implementation navigation with native Java queries and actions.
  The subsequent [hierarchy follow-up](native-jx-inheritors.md) adds JX-only
  descendants and named class/interface markers. Other categories, including
  inferred annotations and functional-expression markers, remain open; this does
  not accept those gaps against ordinary Java.
- The initial slice exposed an injected-document insertion failure when selecting
  the native record **field** candidate `count` in incomplete `state().`
  (`VariableLookupItem.handleInsert`, `1664..1662`); the `count()` accessor was
  separately verified. The [field insertion follow-up](native-field-insertion.md)
  reproduces and fixes that failure, with exact-source and native Undo/Redo checks
  plus 111 passing SDK tests. The separate method gutter follow-up qualifies its
  own bounded scope.
- VS Code ordinary Java rename targets must be open so their document snapshots
  can be checked. Structural JX rename across Maven projects is rejected. Remote
  hosts, arbitrary Java refactorings, class-rename undo/redo in VS Code, and
  browser debugger integration remain unqualified.
- This consumer exercises the supported direct, nongeneric class authoring
  contract. Generic/indirect superclass authoring remains a separate language
  capability; these editor tests do not implement it.

No React conformance total, interaction-pair credit, or GA acceptance flag is
changed by this editor slice. Full local push gate and CI Verify remain necessary
before publication.
