# Native Java method gutters on authored JX ranges

R-28-02b follow-up on the native field insertion fix (`9a09255`), qualified on
macOS ARM64 with Java 25 and IntelliJ `IU-261.25134.95`. This restores method
inheritance markers and their navigation within the tested scope. It does not
establish complete Java gutter or IDE parity.

The subsequent [JX inheritor/class-gutter slice](native-jx-inheritors.md) adds
original JX children to the native queries and qualifies named class/interface
markers, preserving the historical results below.

## Reproduction and native controls

The original class qualification disabled the automatic injected Java marker
pass because `LineMarkerInfo` validates generated offsets against the shorter
host file before mapping them. Merely discarding synthetic markers afterwards
cannot prevent that exception.

The new real daemon-pass regression places an authored implementation/override
after expanded markup. Unchanged production has no method gutter in both JX
cases; an ordinary Java implementation control navigates correctly: **2 failed,
1 passed**. The test invokes the actual gutter click action and checks the opened
document and method-name caret offset, rather than calling the adapter directly.

An initial downward implementation showed the icon but could not navigate from
the injected method to an indexed Java child. The native Java abstract-method
control navigated correctly. The injected method's default file-local search
scope was the difference. A subsequent heavy two-module test exposed the other
direction: widening to the existing project scope incorrectly showed a child
from a module with no dependency. The equivalent native Java test passed;
JX failed. Neither failure is accepted as a compatibility limit.

The abstract redeclaration of a concrete super method also has a direct native
Java/JX icon comparison. The pinned IDE gives the same icon in both cases;
the adapter was not changed based on an assumption about that icon's meaning.

## Adapter contract

`JxJavaLineMarkerProvider` runs on the authored JX PSI. It accepts only a copied
method-name identifier with an exact host range. The symbol remains the original
injected Java PSI, held through a smart pointer; no detached Java copy, invented
symbol or clamped synthetic offset is used.

Java's `SuperMethodsSearch`, `OverridingMethodsSearch` and
`MethodSignatureUtil.isSuperMethod` own hierarchy and signature checks. Downward
queries are restricted to the host module and its dependents and verify the
candidate's actual Java super-method relationship. An owner without a module has
no qualified downward targets. The same query drives detection, tooltip targets
and click navigation. Tooltips use the native formatter and message bundle, with
the native five-target display bound. Upward navigation delegates to `MarkerType`;
downward navigation uses the public `PsiTargetNavigator` on those actual methods.
Native Java gutter settings are honored. Cancellation is checked during scans.

The SDK's automatic injected marker collection remains disabled. The host adapter
restores these method categories without re-enabling the crashing construction
path. Native Java inspections/quick fixes and the existing host Run marker remain
enabled. Class-inheritor, lambda, sibling-override, service and inferred-annotation
categories are not claimed by this slice. Downward navigation to JX-only children
is also not qualified here; the exercised targets are indexed Java source files.

The relevant public extension and primary implementations are
[Line Marker Provider](https://plugins.jetbrains.com/docs/intellij/line-marker-provider.html),
[JavaLineMarkerProvider](https://github.com/JetBrains/intellij-community/blob/master/java/java-impl/src/com/intellij/codeInsight/daemon/impl/JavaLineMarkerProvider.java)
and [MarkerType](https://github.com/JetBrains/intellij-community/blob/master/java/java-impl/src/com/intellij/codeInsight/daemon/impl/MarkerType.java).
Public signatures and annotations were checked against the installed SDK;
moving upstream source does not qualify another IDE version.

## Qualification

The SDK tests exercise upward override/implementation navigation, downward
navigation to Java overrides/implementations, native option disablement while
Run remains available, an unsaved superclass change, and actual generated class
consumer lifecycle methods. Every displayed inheritance marker is anchored to
the exact host PSI leaf; generated descriptor methods are excluded. Additional
controls cover package-private methods across packages, abstract redeclaration,
and two real modules before/after adding their dependency, including the click.
The multi-module fixture is a heavy project: the SDK explicitly prohibits adding
modules to its shared light fixture.

| Check | Result |
| --- | --- |
| Original implementation/override reproduction and native control | 2 failed, 1 passed |
| Two-module regression before scope correction | Native Java passed; JX failed |
| Final focused method/module checks | 13 passed in 18 seconds |
| Complete final IntelliJ SDK suite | 124 passed, zero failures/errors/skips |
| ZIP and Plugin Verifier 1.411 | Built; compatible with IU-261.25134.95, no internal API usage; unchanged 15 deprecated and 18 experimental usages |
| Package byte identity | Current compiler/server JARs match the ZIP contents |

The final ZIP SHA-256 is
`acad12b81d679e7e0041897328754848edd7b59016bcfc348b821cc3c98798e1`.
The preceding method-only implementation had passed 120 SDK tests; those earlier
results are superseded by the final 124-test run after the two-module correction.
The final combined Gradle command completed successfully in 4 minutes 54 seconds,
including a delay fetching the verifier's documented-problem pages. Its earlier
run identified an internal tooltip sorting helper; that dependency was removed,
and the final verifier passed with the configured internal-API failure criterion
unchanged. Tooltip targets retain native query order and use the public formatter.

Run from `tooling/intellij`:

```sh
./gradlew --no-daemon '-PideaLocalPath=/Applications/IntelliJ IDEA.app' \
  test --tests jx.intellij.JxJavaGutterTest --tests jx.intellij.JxJavaGutterModuleTest
./gradlew --no-daemon '-PideaLocalPath=/Applications/IntelliJ IDEA.app' \
  test buildPlugin verifyPlugin
```

From the repository root run
`java tooling/vscode/VerifyPackages.java --intellij-only` to check packaged
compiler/server byte identity. No framework runtime, compiler transformation,
React evidence total or VS Code behavior changes. R-28-02b remains partial and
the full publication gate/CI Verify remain separate requirements.
