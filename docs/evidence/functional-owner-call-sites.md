# Functional owner call-site reproduction

26 November 2026. This is a failing R-29-04 probe on creator-ownership source
`c6f3556`, not a qualified implementation or publication candidate. Production
code is unchanged. Existing creator names and forwarding provenance still pass.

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
