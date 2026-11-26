# Functional owner call-site reproduction

The historical probes below led to the separately qualified
[automatic functional source-site slice](functional-source-sites.md).
Their failures, counts and original scope are preserved here.

26 November 2026. This was a failing R-29-04 probe on creator-ownership source
`c6f3556`, not a qualified implementation or publication candidate. At that
checkpoint production code was unchanged; creator names and forwarding provenance
still passed.

`FunctionalOwnerCallSites.jx` creates the same diagnostic component at two distinct
tags and retains a third tag through `useMemo` before passing it to a forwarder.
Each child captures React's actual development owner stack in a layout effect.
The spec fetches the source maps served with the captured script URLs and uses
Node's public `SourceMap.findEntry` to resolve each original mapping segment.
It does not reconstruct a Java stack, replace URLs or inspect private React data.

The initial native-only attempt used `findOrigin`, which interpolated a column
inside esbuild's longer generated JSX call: source column 55 instead of the tag's
column 7. That was a test defect, not a React failure. Using the original mapping
segment instead produces a real native React pass, **1/1 in 2.9 seconds**.

The selected Maven reactor then passes **191 JVM checks** (92 core, 17 React,
67 compiler and 15 Maven plugin) and TeaVM compilation in **1 minute 31 seconds**.
The shared client run reports **one native React pass and one JX failure in
2.4 seconds**. All three JX position assertions fail independently:

| Creation | Native React source segment | Expected JX source segment | Actual JX source segments |
| --- | --- | --- | --- |
| First tag | `functional-owner-call-sites.jsx:21:7` | `FunctionalOwnerCallSites.jx:17:17` | `NativeTree.java:14:1`, `React.java:53:1` |
| Second tag | `functional-owner-call-sites.jsx:22:7` | `FunctionalOwnerCallSites.jx:18:17` | Same two framework segments |
| Retained and forwarded tag | `functional-owner-call-sites.jsx:17:5` | `FunctionalOwnerCallSites.jx:13:13` | Same two framework segments |

All JX stacks contain `FunctionalOwnerCallSites` and omit `CallSiteForwarder`.
Thus this is a call-site/source-map defect, not a failure of the already qualified
creator identity. Both captured JX frames also have identical generated positions
for all three tags: `materializeJavaView` at `application.js:79016:52` and the
functional wrapper at `application.js:121454:14` in this build. A map-composition
pass alone cannot distinguish sites already collapsed to those positions.

Commands:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl tests/conformance -am package -l /private/tmp/jx-functional-owner-call-sites-package.log
npm run build:bench
BENCH_PORT=59194 npx playwright test -c tests/conformance/playwright.config.js \
  -g 'functional-owner-call-sites:' --project=reference --project=jx --workers=1
```

The first correction experiment will use distinct static native construction
factories through public React APIs and compose the actual TeaVM-to-generated-Java
and generated-Java-to-`.jx` maps. It must retain the forwarded creation site.
Compiler/runtime/JAR metadata changes follow only if that experiment passes.
No private React stack mutation, global Error hook, eval or invented source URL
is proposed. This probe has no full bench, mutation or release-gate credit.

References: [React owner stacks](https://react.dev/reference/react/captureOwnerStack),
[TeaVM source-map configuration](https://www.teavm.org/docs/tooling/debugging.html),
and [Node SourceMap mapping segments](https://github.com/nodejs/node/blob/v22.x/doc/api/module.md#sourcemapfindentrylineoffset-columnoffset).

## First factory experiment: distinct JavaScript sites, missing TeaVM attribution

`NativeFactorySites.jx` is an explicit interoperability fixture. It declares three
static native factories on distinct source lines, then a real React component
invokes those functions; the third element is memoized and forwarded. These are
factory declaration positions, not an automatic compiler-generated tag mapping.

The selected reactor passes the same **191 JVM checks** and TeaVM compilation in
**37.965 seconds**. The two client checks again report **native React pass / JX
failure in 2.4 seconds**, with all three source-position assertions failing.
The raw JavaScript first-site frames now differ: `firstSite:136379:27`,
`secondSite:136384:27` and `retainedSite:136389:27` in this generated bundle.
However, TeaVM attributes all three to generated `NativeFactorySites.java:50:1`.
Composing the actual compiler `jx-map-v1` maps that synthetic descriptor position
to the component annotation, `NativeFactorySites.jx:13:1`, rather than the actual
factory declarations at lines 19, 20 and 21.

This proves that separate `@JSBody` methods alone do not supply the required
source locations. Neither the expected positions nor the source maps were changed
to hide the failure. The next isolated experiment can emit the original bytecode
location through TeaVM's public JavaScript generator SPI, or emit an actual
factory module with an original source map. Neither approach has passed yet.

## Public generator experiment: distinct, correctly mapped factory locations

The test-only `OwnerSiteGenerator` uses TeaVM 0.16.0's public `Generator`,
`GeneratorContext`, bytecode `TextLocation` and `SourceWriter` APIs. It finds the
single actual call to each factory in the owner's bytecode initializer, then
emits that location for the native function which calls `React.createElement`.
It loads no application class and does not construct or alter React stack data.

The first generator attempt added a new debug-location layer with
`enterLocation`. It compiled (191 JVM checks and TeaVM, 1 minute 3 seconds), but
the same two client checks remained native-pass/JX-fail: all factory bodies mapped
to Java line 18. Inspection of the pinned source explains this result: the
source-map iterator selects debug layers using class/method identity; the new
location-only layer was not selected. Emitting the original location on the
current writer layer, including statement boundaries and an explicit location
reset afterwards, fixes this narrow experiment. No TeaVM implementation is
modified.

The initial corrected run passed **191 JVM checks and TeaVM in 34.182 seconds**
and **both Chrome client checks in 2.0 seconds**. A stronger final probe makes the
preceding markup multiline, so source-map composition cannot succeed merely
because Java and `.jx` line numbers happen to match. It passes the same **191 JVM
checks and TeaVM in 1 minute 1 second**, then **both Chrome checks in 3.5 seconds**:

| Factory | Generated Java declaration | Authored `.jx` declaration |
| --- | --- | --- |
| First | `NativeFactorySites.java:21` | `NativeFactorySites.jx:23` |
| Second | `NativeFactorySites.java:22` | `NativeFactorySites.jx:24` |
| Retained and forwarded | `NativeFactorySites.java:23` | `NativeFactorySites.jx:25` |

Every assertion follows the actual captured native stack frame, served
JavaScript map and generated `jx-map-v1`; it also requires the Java and authored
line numbers to differ. Creator names and absence of the forwarder in the owner
chain remain checked. The original automatic-tag reproduction is intentionally
still RED: this is an interoperability experiment, not an implemented compiler
feature. The factory declaration is the attributed site; arbitrary later calls
to the same factory do not gain separate locations. Tag-column mapping, automatic
emission, published composed maps, JAR metadata, production/hydration/hot mode and
publication are not qualified by these two client checks. No result table or
interaction credit was added.

Final commands:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl tests/conformance -am package -l /private/tmp/jx-functional-owner-generator-shifted.log
BENCH_PORT=59194 npx playwright test -c tests/conformance/playwright.config.js \
  -g 'native-factory-sites:' --project=reference --project=jx --workers=1
```

The inspected primary source is the installed
`org.teavm:teavm-core:0.16.0:sources` artifact, particularly `SourceWriter`,
`DebugInformationBuilder`, `SourceLocationIterator` and `SourceMapsWriter`.
The experiment relies only on the public generator/writer API; reading those
implementations explains the failed attempt and does not introduce a private
runtime dependency.
