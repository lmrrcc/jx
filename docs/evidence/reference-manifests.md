# R-30-04c1: Java/JAR reference manifests

Status: source `304af18` qualified locally on 26 November 2026. Maven package
passes 60 core, 2 React, 60 compiler and 20 plugin tests; the new coverage includes
seven metadata/scanner tests and five generation tests. Five production Node
checks, 42 production React/JX action/postback checks and eight additional checks
against actual development React with StrictMode pass. Integration, mutation,
the complete gate and Verify remain pending.

The [decision](../decisions/0009-java-reference-manifests.md) defines the bounded
version-one contract. The consumer is the real notes Server Functions and native
form POST/hydration proof, whose host, browser and normal-React SSR worker now use
the generated registries. The existing production and StrictMode cases passed
again using the generated registries.

## Compiling consumer

The shared contract JAR declares real typed fields using shared ID/schema
constants, for example:

```java
@ServerReference(id = PREVIEW_ID, module = "notes-server", exportName = "preview",
        inputSchema = INPUT_SCHEMA, outputSchema = OUTPUT_SCHEMA)
public static final ServerFunction.Contract<PreviewInput, PreviewOutput> PREVIEW =
        new ServerFunction.Contract<>(PREVIEW_ID, PREVIEW_INPUT, PREVIEW_OUTPUT);
```

The `references` Maven goal indexes compiled annotations and signatures during
`process-classes`. A consumer configures its `referenceBuild` plus exact
`referenceModules` bindings for `serverBridge`, or `browserBridge` and
`ssrBridge`. The generator owns only files listed in its versioned output ledger.
Canonical project-relative bridge paths cannot escape through `..`, absolute
paths or symlinks. The generated `config.cjs` verifies build inputs before webpack.

## Checks passed locally

- JVM: actual javac producer classes, no static initialization, source-less JAR
  roundtrip, field descriptor/generic checks, canonical UTF-8, duplicates,
  malformed/stale/forged/partial-owner indexes and size limits.
- JVM: deterministic consumer output/provenance, exact bindings, generated export
  aliases, bounded owned paths and rejected output without external directories.
- Node: generated wrapper exports are the real native TeaVM functions, runtime
  contract mismatches reject module startup, handler results are wire strings,
  and foreign/bound functions cannot impersonate an original export attestation.
  Real exports also execute under aliases `runtime`, `checked`, `describe`,
  `eval`, `arguments` and `__jxRef0` without syntax/helper collisions.
- Node: changed producer bytes, a new unindexed class, a truncated private input
  ledger and a tampered manifest fail build validation. Fault injection uses
  private input copies.
- Chrome/HTTP: the existing production and actual development StrictMode
  action/postback tests, retaining native no-JS submission, DOM identity, exact
  mutation counts, request isolation and denied metadata/authority cases.

Commands used:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/rsc-proof/client,tests/rsc-proof/server -am package
NODE_ENV=production node --conditions=react-server --test --test-timeout=10000 tests/rsc-proof/actions/reference-registry.test.js
npm run build:server-functions
ACTIONS_PORT=59185 node_modules/.bin/playwright test -c tests/rsc-proof/actions/playwright.config.js --workers=1
ACTIONS_MODE=development npm run build:server-functions
ACTIONS_PORT=59185 ACTIONS_MODE=development node_modules/.bin/playwright test -c tests/rsc-proof/actions/playwright.config.js -g StrictMode --workers=1
```

The final Maven run took 21.558 seconds; final browser runs took 10.4 seconds
(production) and 3.8 seconds (development). These are execution records, not
performance claims. Build log: `/private/tmp/jx-reference-manifests-build.log`.
The strict script leaves fixture assets in development mode. `npm run
test:server-functions` first rebuilds production and runs the new Node checks,
then the production browser suite and the actual development StrictMode suite.

The first plugin test run exposed a macOS temporary-path alias in its expected
path; the fixture now canonicalizes its project root. Review also found export
binding/helper collisions and an input ledger whose hash was initially unbound;
the final passing JVM/Node tests cover those corrections. Negative module-import
checks are explicitly run with production React. An exploratory run against
development React terminated Node during a rejected module evaluation; this
record does not qualify development loader error recovery.

Existing RSC Node/browser regressions, integration gate, curated mutation and
Verify remain pending for this source. No new pair-coverage credit is claimed.

Bounds: 1 MiB per class/index/generated file, 1,024 declarations per index,
16,384 producer classes, 64 MiB aggregate class/archive input, 256 producer inputs,
128 module bindings and 4,096 tracked input files. Each ID/export/schema and
signature has its own validated bound. The build rejects unsupported shapes.

The archive digest covers the full imported JAR. Exploded-directory freshness
covers every owned class path and its bytes; adding a new owner requires
rerunning Maven. It excludes resources/index files and bounds traversal to
65,536 entries without following class symlinks. General generated proxies/Flight codecs, upload policy,
streaming production SSR, Spring integration and deployment compatibility remain
separate work.
