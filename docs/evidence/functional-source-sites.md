# Functional owner source sites

26 November 2026. This source slice fixes the automatic-tag failure recorded in
[the reproduction and public-generator experiment](functional-owner-call-sites.md).
Source `9ab1344` builds on creator ownership `c6f3556` and the isolated experiment
`f368280`.
R-29-04 remains partial: the qualification below does not include publication,
dependency-JAR source metadata or hot-generation attribution.

Integration update, 2 December 2026: the source factories now coexist with the
retained hot-view binder. A compiler regression found and repaired accidental
inclusion of generated diagnostic-holder names in hook fingerprints; analysis
lowering again excludes source attribution, while final output retains it. The
selected JVM/TeaVM reactor and the new fingerprint regression pass. Attribution
through actual hot generations, final lazy-map publication and dependency-JAR
metadata remain separate acceptance gaps.

The combined runtime/compiler is accepted through PR99 at `8b67e09`. Subsequent
selected [mutation qualification](mutation-runner.md) detects both dropped source
sites and excessive conversion depth after passing baselines. The first dropped-
site attempt timed out and was rejected as unusable; its unchanged retry completed.
This adds two bounded witnesses, not a complete registry or R-29-04 acceptance.

## Implemented contract

Build lowering gives each markup tag a distinct static `SourceSite` field in a
package-private companion. Its classfile marker is `GeneratedSourceSite` version
1. The existing `Views` factories, record constructors and renderer providers
remain compatible; the new compiler-facing `SourceViews` factories carry the
site to an additive SPI callback whose default delegates to the old callback.
Java evaluates arguments and normalizes children before the temporary construction
scope. Nested scopes restore the previous site, including after an exception;
provider reentrancy remains rejected. This uses the existing per-thread core
mechanism, not a request or asynchronous context API. Core has no TeaVM dependency.

Companion names avoid identifiers in the authored unit and top-level types in the
source batch. The generated companion is included in output ownership, so ordinary
cleanup removes its classes. Its name never enters hook checkpoint signatures:
hook analysis and the native Java editor projection retain the previous lowering.
Types outside the source batch still receive ordinary javac collision diagnostics;
the compiler does not load arbitrary dependency classes to choose a name.

The optional React renderer resolves the compiled site to a native factory. The
public TeaVM generator SPI reads classfile annotations and actual initializer
locations without loading or initializing application classes. It walks each
initializer once, validates field shape/version and unique initialization, and
emits a real function calling `React.createElement` at that source location.
There are at most 4,096 sites per class, 65,536 sites and 65,536 scanned classes
per generated application. No React-private stack fields, global Error patch,
invented source URL, eval, extra reconciliation node or replacement renderer is
used. The existing weak native element cache keeps retained/forwarded provenance.

The Maven `browser` goal composes its actual esbuild map with generated-Java-to-JX
segments before publishing it. Each project-owned `.jxdebug` v2 receipt binds the
UTF-8 SHA-256 of the authored source, generated Java **and serialized `.jxmap`**.
The served TeaVM source content must match that Java snapshot. The final map uses
`jx-src/<relative source>` and the exact original `sourcesContent`; unrelated
Java/dependency coordinates and name/source deltas remain intact. Missing old
debug metadata keeps the original Java map; present invalid/stale metadata rejects
publication instead of publishing a misleading location.

Composition bounds inputs to 64 MiB per browser map, 16 MiB per source/map input,
4,096 owned files, 65,536 source entries and two million mapping segments. It also
bounds combined owned contents and output to 64 Mi UTF-16 units. Ownership paths,
source-root containment, UTF-8, version, ranges and VLQ integers are validated.
New unowned metadata is not overwritten; rename/deletion removes the owned receipt.

## Observable evidence

`FunctionalOwnerCallSites.jx` has two distinct tags, two tags on the same line,
and a memo-retained tag passed through another Java component. For all five,
the shared spec captures the actual development owner stack, checks the original
creator name and absence of the forwarder, fetches its actual script/map, and
requires the exact authored tag line **and column**. It never supplies the expected
tag offset as an input to map composition. `NativeFactorySites.jx` preserves the
separate native-factory control, including genuinely different generated-Java and
authored-JX line numbers.

Client and hydration require the final Maven-published `.jx` map and exact
`sourcesContent`. Lazy mode is explicitly a two-stage witness: the lazy bundler
still publishes Java coordinates; the spec verifies the served Java snapshot and
composes the real compiler segments. That proves its retained call site, **not**
publication of a final `.jx` map by the lazy bundler. Static mode checks identical
initial HTML only; it cannot capture a live owner stack.

Checks actually completed on this worktree:

| Check | Result |
| --- | --- |
| Selected Maven reactor including actual TeaVM browser/server/lazy compilation | 205 JVM tests: 98 core, 17 React, 70 compiler, 20 Maven plugin; 32.855 s |
| Final automatic-tag and explicit-factory probes, all eight projects, one worker | 16/16 Chrome; 24.6 s |
| Runtime utilities including genuine production, component clones, raw/live class defaults, and the two probes in client/hydrate/static | 38 passed; four previously declared production exclusions |
| Memoized portal state, context and parent bailout regression, client/hydrate/static | 6/6 Chrome; 21.1 s |
| Final plugin receipt lifecycle and map rejection tests | 10/10; 4.061 s |
| Final cross-unit helper-name collision, real javac consumer and stable hook signatures | 3/3 focused compiler tests; 2.311 s |

The final metadata-cleanup assertions and cross-unit name-selection delta were
qualified by the two focused JVM runs after the selected package; the full reactor
was not repeated after those narrow changes. The browser runtime/generator and
the compiled consumer output used for the Chrome runs were unchanged by them.

The core tests exercise absent/legacy providers, metadata validation, normalization,
failure identity, nesting, reentrancy and two coordinated threads through isolated
class loaders. The compiler consumer executes mutable local child expressions,
so a new closure requirement or reordered evaluation would fail. Plugin negatives
include a changed but still valid source-map anchor with unchanged source/Java,
stale snapshots, source escape, malformed VLQ/JSON and metadata ownership cleanup.

The selected development esbuild bundle reports roughly 8.3 MiB versus the earlier
7.3 MiB on the same fixture base. This unminified diagnostic observation is not a
production-size or performance claim. Production owner-stack absence and `act`
behavior pass, but elimination/cost of diagnostic factories in production remains
to be measured separately.

`owner-source-site-dropped` is a new curated mutation candidate. The existing
`owner-stack-conversion-depth` target now wraps the attributed factory call; its
new target needs fresh mutation qualification. Neither was run for this slice.
The full conformance/result tables, interaction credit, push gate and Verify were
not updated or claimed from focused runs.

## Remaining boundaries

- Publish composed `.jx` maps from the real lazy/chunk bundler, rather than relying
  on a test-side second stage.
- Define optional dependency-JAR debug/source packaging without changing the
  already separate component ABI2 contract or copying producer sources implicitly.
- Integrate and qualify source attribution in the hot binding path; this base
  deliberately retains its existing hot behavior.
- Qualify arbitrary Java factory calls, wider debugger/error-stack behavior,
  minified production cost and additional browsers independently. The precise
  claim here is the compiler-authored functional tag and retained creator.

Commands include the Maven package log
`/private/tmp/jx-functional-owner-source-sites-package.log`, focused metadata log
`/private/tmp/jx-functional-owner-source-sites-metadata-tests.log`, and the final
name-collision log `/private/tmp/jx-functional-owner-source-sites-names.log`.
Chrome uses `BENCH_PORT=59194`, the existing conformance configuration and one
worker. Source APIs are the installed TeaVM 0.16.0 public generator/writer API,
[React captureOwnerStack](https://react.dev/reference/react/captureOwnerStack)
and [Node SourceMap.findEntry](https://github.com/nodejs/node/blob/v22.x/doc/api/module.md#sourcemapfindentrylineoffset-columnoffset).
