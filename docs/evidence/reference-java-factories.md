# R-30-04c2a: typed Java reference companions

Status: locally qualified source `4e4bd92`, on top of the manifest slice
`11914c4`, on 2026-11-26. Maven, production Node and production/development Chrome
checks below passed. Integration, full regression, mutation, gate and Verify are
still pending; this is not R-30 completion or a production Spring protocol claim.

## Boundary

The `reference-sources` Maven goal runs during `generate-sources`, before normal
Java compilation, and reads the verified indexes in already-built dependency
JARs/directories. It adds its owned source directory to the consumer's compile
roots. Producers continue to declare typed contracts; no application class is
loaded, no static initializer executes during generation, and annotation
processing is disabled.

The producer `references` goal moves to `compile`, after the default javac goal,
so a downstream reactor consumer can generate companions even when the requested
lifecycle stops at `compile`. Maven runs packaging-provided goals before goals
added in the POM for the same phase. [Maven lifecycle ordering](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html)
The package log proves producer javac, producer indexing, consumer source
generation and consumer javac execute in that order. A separate clean
compile-only bootstrap was not run.
Building the JX Maven plugin itself from a fresh checkout still uses the normal
repository package/install bootstrap; this does not claim a plugin can execute
before its own descriptor has been built.

The generator uses the standard [JavacTask](https://docs.oracle.com/en/java/javase/25/docs/api/jdk.compiler/com/sun/source/util/JavacTask.html)
and [Elements](https://docs.oracle.com/en/java/javase/25/docs/api/java.compiler/javax/lang/model/util/Elements.html)
APIs to resolve real public declarations. It validates the selected owner class
bytes against the verified producer index, rejecting stale or shadowed owners,
then checks the real contract field, concrete generic types, array components,
public enclosing types and named-module package exports. Generic nested source
names come from the compiler's type model. The ordinary Maven classpath remains
the compilation model; this goal does not infer or qualify an application's JPMS
module graph. Diagnostics identify the owner, field and reference ID; source-less
JARs do not provide a fictitious `.jx` line or column.

For the actual shared `NoteContracts` producer, generated consumers use:

```java
ServerFunction<PreviewInput, PreviewOutput> preview =
        NoteContractsReferences.bindPREVIEW(nativeFlightReference);

JSObject save = NoteContractsReferences.exportSAVE(
        verifiedContext, notes::save);
```

These methods preserve the existing native React reference, typed input/output
and form handler APIs. Before delegation they compare the actual runtime
contract's ID and codec schemas with the producer declarations. They do not
serialize arbitrary objects, infer a codec, create an endpoint, authenticate a
request or capture a previous request's credentials. The explicit context
supplier still runs per invocation before input decoding; the handler still
authorizes the addressed resource and treats previous UI state as untrusted.
The bind methods validate the Java contract; they do not inspect React-private
function fields to attest an arbitrary incoming native function's ID. The
framework decoder/typed props binding supplies the corresponding native Flight
reference, and the server still admits only its own allowlisted operations.

The real browser/normal-React SSR `PostbackBindings` and server
`ActionServerEntry` now call generated factories. The explicit negative signature
probe remains a manually bound foreign contract, so its mismatch witness is not
removed. The existing generated module registry and host admission checks remain
in force.

## Local evidence

| Check | Observed result |
| --- | --- |
| New compiler contracts | 6 passed: real javac producer JAR/consumer, generic nested types and arrays, dollar-containing nested identifiers, no producer initialization, accessibility/raw/module-export rejection, missing/stale/shadowed owners, deterministic output and runtime contract drift |
| New output-ownership contracts | 5 passed: preserve user files, remove only owned obsolete sources, reject changed headers/foreign ledgers, invalid output, symlinks and dangling user links |
| Consumer reactor package, no install | 60 core, 2 React, 66 compiler and 25 plugin tests passed; both Java browser/server consumers compiled to TeaVM; 18.073 seconds |
| Production registry Node checks | 5 passed against the actual native exports, including ID/schema mismatch, module binding collisions, stale producers/ledger tampering and public/private separation |
| Production actions and postback | 42 React/JX checks passed in Chrome, 11.5 seconds |
| Actual development StrictMode | 8 React/JX checks passed in Chrome, 4.2 seconds |

The first focused JVM run established an output-ownership defect: replacing an
old generated file with a dangling user symlink made `Files.exists` return false,
so obsolete cleanup deleted the link instead of rejecting it. The new regression
failed with “Expected java.io.IOException to be thrown, but nothing was thrown.”
Ancestor validation now recognizes dangling links before any write or deletion;
the subsequent package passed all five ownership checks. The six real-javac
generator tests passed before and after that correction.

The local logs are `/private/tmp/jx-reference-java-factories-contracts.log` (RED)
and `/private/tmp/jx-reference-java-factories-build.log` (GREEN). Commands from
the repository root were:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl jx-maven-plugin -am -Dtest=ReferenceJavaGeneratorTest,ReferenceSourcesOwnershipTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl tests/rsc-proof/client,tests/rsc-proof/server -am package
npm run build:server-functions
NODE_ENV=production node --conditions=react-server --test --test-timeout=10000 \
  tests/rsc-proof/actions/reference-registry.test.js
ACTIONS_PORT=59185 node_modules/.bin/playwright test \
  -c tests/rsc-proof/actions/playwright.config.js --workers=1
ACTIONS_MODE=development npm run build:server-functions
ACTIONS_PORT=59185 ACTIONS_MODE=development node_modules/.bin/playwright test \
  -c tests/rsc-proof/actions/playwright.config.js -g StrictMode --workers=1
```

The final assets are development bundles after the StrictMode check. The normal
production build command must run before the production suite. Existing TeaVM
JSBody parser warnings remain in the package log; the exercised native exports
and HTTP/browser paths passed, rather than treating compilation alone as proof.
The broader RSC Node/browser regression, full conformance, mutations, integration
gate and Verify were not rerun for this slice. No new feature-pair credit is added.

R-30-04c2b still needs a separate client-component props contract/JAR and explicit
Flight codec ownership before generating client proxies or authoring directives.
General Flight values, upload policy, production streaming, deployment
compatibility, Spring integration and server-cache invalidation remain open.
