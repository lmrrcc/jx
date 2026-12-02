# Native hierarchy discovery and class gutters for JX

R-28-02b follow-up on `2f0bf34`, measured on 26 November 2026 with
IntelliJ `IU-261.25134.95`, its Java 25 runtime, and macOS ARM64. This slice
adds authored JX children to the native Java hierarchy queries and maps named
class/interface inheritance gutters to the original source. It is not complete
Java IDE parity.

This records the original `398db36` slice. The subsequent
[incremental maintenance evidence](native-hierarchy-incremental.md) replaces
its whole-PSI-invalidated pointer cache with per-file lexical summaries and
current original-PSI resolution. The measurements below remain historical.

## Reproduction and boundary

The unchanged method-gutter implementation passed the ordinary Java controls,
but did not discover JX-only descendants or expose JX class gutters: the initial
SDK run had **8 failures and 4 passes**, including the measurement test. The
native resolver already recognized each child as a subclass. The missing
boundary was discovery: JX's injected Java declarations do not populate Java's
source stub index.

`JxDirectInheritorsSearch` implements the public
`com.intellij.directClassInheritorsSearch` extension. Its candidates are original
injected Java classes with copied authored anchors, held by smart pointers in a
project-owned cache. A lexical superclass-name lookup narrows candidates;
`PsiClass.isInheritor` remains the authority on their relationship. Java still
owns deep traversal, override matching, overloads and symbol resolution. No
detached PSI, application class loading, private Java index or fabricated symbols
are introduced.

The cache invalidates on PSI, VFS, project-root and indexing-state changes. It
uses the existing projection's source budgets (10,000 files, 4 Mi characters per
file and 64 Mi total characters), plus a 100,000 authored-class candidate bound.
An exceeded class bound emits a warning and leaves later declarations outside
the index. Thus oversized workspaces do not receive an unbounded completeness
promise. Scans check cancellation; searches respect global/local scopes,
anonymous-class inclusion and native sealed-permits handling. An anonymous base
has no named descendants and does not become a null map lookup.

The class-gutter adapter uses the same original Java hierarchy and filters
downward targets by the owning module and its dependents. Native Java settings,
icons, message formatting and the native target chooser are retained. A first
candidate found the correct JX method but navigated to generated offset 184
instead of authored offset 154. The final click maps only the selected symbol's
copied name to the host document, after the native chooser has selected its
original PSI target; it does not substitute a different symbol or clamp offsets.
Class names after expanded markup use this same mapping.

The SDK's automatic injected-marker pass stays disabled because it constructs
markers before mapping synthetic offsets. The host adapter now covers the
qualified method and named class/interface categories. Lambda/functional
expression, sibling-override, service, inferred-annotation and remaining gutter
categories are still open. This slice changes no VS Code or framework behavior.

Primary API/implementation references:
[direct inheritor search](https://github.com/JetBrains/intellij-community/blob/master/java/java-indexing-api/src/com/intellij/psi/search/searches/DirectClassInheritorsSearch.java),
[Java direct inheritor implementation](https://github.com/JetBrains/intellij-community/blob/master/java/java-indexing-impl/src/com/intellij/psi/impl/search/JavaDirectInheritorsSearcher.java),
[native class markers](https://github.com/JetBrains/intellij-community/blob/master/java/java-impl/src/com/intellij/codeInsight/daemon/impl/JavaLineMarkerProvider.java),
and [native target chooser](https://github.com/JetBrains/intellij-community/blob/master/platform/lang-impl/src/com/intellij/codeInsight/navigation/PsiTargetNavigator.kt).
Signatures were checked against the installed pin; current upstream source is
context, not evidence of compatibility with other IDE releases.

## Executable checks

The SDK tests compare ordinary Java and JX parent/child combinations, direct and
deep queries, method overrides, original PSI identity, actual gutter clicks and
the opened source/caret. They include interfaces, nested declarations after
markup, anonymous/local classes and scopes, sealed permits, unsaved closed-file
changes, deletion, native option disablement, and two real modules before/after
adding their dependency. Native Run remains available when inheritance markers
are disabled. Settings are configured before the real daemon pass; these tests
do not claim a settings-dialog UI automation.

The complete SDK suite passes **146 tests in 29 suites**, with zero failures,
errors or skips. The plugin ZIP builds and bundles the existing qualified
compiler/server JARs byte-for-byte. Plugin Verifier 1.411 reports compatibility
with `IU-261.25134.95`, zero internal API usages, 16 deprecated and 19 experimental
usages (one additional each: public `ReadAction.compute` and the native query's
language filter). These warnings and the exact IDE pin remain compatibility
constraints. The combined SDK/build/Verifier command completed in 4 minutes
2 seconds; no validation or verifier failure criteria were disabled.
The ZIP SHA-256 is
`ea3d1fca1b2ec23b6ffecaa0891e2e5967c2ff2862562cc01c499b740b23724f`.

## Targeted cost measurement

`JxInheritanceScaleTest` uses 100 actual components and a separate, already
working Java hierarchy. The same complete query must return the original Java
child both before and after the extension. Thirty warm samples follow three
warmups. Exact source mapping is measured separately. The initial implementation
scanned all 100 JX projections for every query; this measured regression motivated
the candidate cache, rather than an unmeasured optimization.

Raw samples are preserved for the [baseline](native-jx-inheritors-baseline.tsv),
[discarded repeated scan](native-jx-inheritors-scan.tsv), and
[final candidate](native-jx-inheritors-final.tsv). Times below are milliseconds;
p50/p95 use the nearest-rank sample, not an estimated population percentile.

| Operation | Baseline p50 / p95 | Repeated scan p50 / p95 | Final p50 / p95 |
| --- | --- | --- | --- |
| Existing native query with 100 unrelated JX components | 0.0132 / 0.0185 | 8.1464 / 9.6277 | 0.0059 / 0.0130 |
| Exact Counter identifier mapping | 0.0301 / 0.0413 | 0.0123 / 0.0138 | 0.0120 / 0.0160 |
| Query returning both Java and JX children | unavailable | not measured | 0.0105 / 0.0221 |

The final mapping series runs after adding one ordinary JX subclass to the 100
components; the Counter identifier and mapping assertion remain identical.
This small timing difference is not evidence of a mapping optimization.
The first query after the existing project projection took **76.1 ms**; the first
query after adding the JX subclass took **76.7 ms**. Both include rebuilding the
candidate cache. Invalidation currently includes all PSI changes, so these costs
are not hidden behind warm measurements or claimed to be an incremental update.
The SDK test runtime was `25.0.3+9-b329.124` on macOS `26.5.1`, `aarch64`.

The candidate also records the first query after a project projection and the
first query after adding a JX inheritor, separately from warm samples. A final
series includes that actual JX inheritor and asserts both Java and JX targets;
the baseline lacked that capability, so its cost is not a before/after speedup.
These are in-process SDK micro-measurements on one machine under shared build
load. They do not establish cold IDE startup, user typing latency, a GA p95 budget
or workspace scalability beyond this fixture.

Reproduce from `tooling/intellij`:

```sh
./gradlew --no-daemon '-PideaLocalPath=/Applications/IntelliJ IDEA.app' \
  test --tests jx.intellij.JxInheritanceTest \
  --tests jx.intellij.JxInheritanceScaleTest --tests jx.intellij.JxJavaGutterModuleTest
./gradlew --no-daemon '-PideaLocalPath=/Applications/IntelliJ IDEA.app' \
  test buildPlugin verifyPlugin
```

The full publication gate and CI Verify remain separate requirements. R-28-02b
stays partial until the remaining native action categories are qualified.
