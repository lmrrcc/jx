# R-30-04c2b: shared client props and generated bootstrap

Source `782af21` is locally qualified on 2026-11-26, on top of the typed-reference
factory slice `3e09f5d`. This is the first complete data-props vertical slice of
04c2b. Integration, full conformance, mutations, gate and Verify remain pending.
Native Flight values/references are still a separate codec boundary; this does
not close R-30, R-31 or G0.

## Exercised application boundary

The ordinary Java `CounterProps` record and its `WireCodec<CounterProps>` live in
the shared contract JAR. A field-level `@ClientReference` declares its public
`ClientPropsContract<CounterProps>` and shared ID/schema constants. The server and
client compile that JAR independently. Their only wire value is the codec's
bounded string, carried inside React's actual Flight protocol.

The server uses the generated `CounterPropsReferences.bindCONTRACT(nativeRef)`
to obtain `ComponentType<CounterProps>`. The client exports its `.jx` component
with the generated `exportCONTRACT(Counter.JX, Counter.Props::new)` factory. The
adapter is ordinary typed Java and bridges the shared record to the authored
component's nested props record. Neither factory invokes an application component;
React remains responsible for rendering and hooks.

The Java entry exports one public native method:

```java
private static final JSObject MODULE = ReactClientReferences.module(List.of(
        CounterPropsReferences.exportCONTRACT(Counter.JX, Counter.Props::new)));

@JSExport
public static JSObject clientReferences() {
    return MODULE;
}
```

Maven generates browser and normal-React SSR ESM bootstrap modules from that
entry. The browser module starts with `'use client'`; its SSR counterpart does
not. Both validate the exact declared ID set, native function and schema metadata
before exporting the original function under the manifest's declared export name.
There is no hand-authored JavaScript Counter props encoder, decoder or bootstrap.
The old proof module path is only a compatibility re-export; the real Flight
manifest and webpack configuration use the generated module directly.

This follows React's [client module boundary](https://react.dev/reference/rsc/use-client).
The framework transport remains pinned to React 19.3.1 because React explicitly
warns that [RSC framework/bundler APIs do not follow minor-version semver](https://react.dev/reference/rsc/server-components).

## Construction, ownership and errors

- `ClientPropsContract` validates a public logical ID and a non-null codec/schema.
  Encoded strings are non-null and at most 65,536 UTF-16 code units. Decode checks
  that bound before invoking the codec. Null Java props are permitted only when
  the codec represents them explicitly; missing transport fields are rejected.
- The envelope contains exactly `__jxClient`, `__jxSchema`, and `__jxProps` string
  fields. ID/schema equality and bounds are checked before decoding. Accessor
  fields and unexpected fields are rejected. This is an explicit JX envelope,
  not a promise to serialize every native React/Flight value.
- A bound/exported descriptor retains its pure codec and adapter for its runtime
  lifetime. Schema mutation after binding fails. No request identity or mutable
  application state belongs in the shared codec. An export/module is native to
  its TeaVM generation and is not a portable checkpoint.
- `module` copies a list of 1–1024 exports, rejects duplicate IDs and returns a
  frozen namespace with a null-prototype ID dictionary. Its metadata lookup
  attests only its own original native functions. No global strong export cache
  or request context is added.
- Codec/adapter errors are not swallowed. The native SSR probe proves that React
  receives the exact Java Throwable from the decoder, using TeaVM's public
  `JSExceptions.getJavaException` boundary to check identity.
- Generated factories also compare the real runtime contract ID/schema against
  verified producer metadata before binding/export. Registration is not server
  authority. Action admission explicitly accepts only FUNCTION/FORM metadata;
  an HTTP request naming the client ID is rejected without a write.

The added `CLIENT_PROPS` index kind carries the actual shared contract field
signature. Legacy class-level CLIENT declarations remain supported. Readers that
do not recognize the added kind reject it rather than guessing a protocol. A
general rolling deployment ABI is not established by this local index extension.

## Maven lifecycle and provenance

Producer indexing still runs at `compile`, after javac. Consumer
`reference-sources` runs at `generate-sources`, reads verified dependency
JARs/directories through javac's public type model, and generates the typed
companions before consumer compilation. Tests compile a source-less producer
JAR and a normal Java consumer, including shared client props alongside function
and form contracts.

The application module separates the early index execution from its configured
registry execution at `prepare-package`, after TeaVM. The latter reads the actual
compiled browser/SSR entries, checks owned canonical paths and a 16 MiB per-entry
bound, and includes their bytes/hashes in the private input ledger. The generated
webpack configuration rejects a modified compiled entry before bundling. Source
bridge files retain the earlier 1 MiB bound. No producer class or application
initializer is executed by Maven metadata/source generation.

The real reactor `package` executed this sequence and produced both environments.
This does not claim a fresh isolated consumer can use an unpublished Maven plugin
without the repository's normal plugin bootstrap.

## Actual local checks

| Boundary | Result |
| --- | --- |
| Final Maven reactor package, no install | 66 core, 2 React, 66 compiler, 26 plugin tests passed; both TeaVM consumers built; 28.689 seconds |
| New core props contract | 6 JVM tests: construction, UTF-16 limits/order, codec-defined null, fresh decoded values and original failures |
| Generated JAR consumers and registry | Existing 6 real-javac generator tests now include typed client bind/export and mismatch checks; new bootstrap registry contract covers both environments, provenance and entry/configuration limits |
| Normal-React client props/bootstrap | 6 Node tests passed: actual Java SSR, stable export/module, schema/bounds before decode, accessor rejection, nullable roundtrip, original Java Throwable, forged/missing/extra bootstrap entries and stale compiled bytes |
| Existing RSC regression | 28 Node tests passed, including cache/request isolation, async observer context, failure/abort and browser artifact separation |
| Real generated-module Flight application | 4 reference/JX Chrome checks passed; lazy chunk load, actual Flight bytes, independent interactive counter and operation while offline; 2.1 seconds |
| Existing native export registry | 5 production Node checks passed |
| Server Functions/postback regression | 42 production reference/JX Chrome checks passed, including denial of the client ID as a server action; 11.8 seconds |
| Actual development StrictMode regression | 8 reference/JX Chrome checks passed; 4.0 seconds |

The final package log is `/private/tmp/jx-client-reference-props-final-build.log`.
Reproduce the exercised commands from the repository root:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl tests/rsc-proof/client,tests/rsc-proof/server -am package
node --test --test-timeout=10000 tests/rsc-proof/client-props.test.js
npm run build:rsc
node --conditions=react-server --test --test-timeout=10000 \
  tests/rsc-proof/server-smoke.test.js tests/rsc-proof/artifacts.test.js \
  tests/rsc-proof/cache.test.js tests/rsc-proof/async-context.test.js \
  tests/rsc-proof/observer-error.test.js
RSC_PORT=59185 node_modules/.bin/playwright test \
  -c tests/rsc-proof/playwright.config.js --workers=1
npm run build:server-functions
NODE_ENV=production node --conditions=react-server --test --test-timeout=10000 \
  tests/rsc-proof/actions/reference-registry.test.js
ACTIONS_PORT=59185 node_modules/.bin/playwright test \
  -c tests/rsc-proof/actions/playwright.config.js --workers=1
ACTIONS_MODE=development npm run build:server-functions
ACTIONS_PORT=59185 ACTIONS_MODE=development node_modules/.bin/playwright test \
  -c tests/rsc-proof/actions/playwright.config.js -g StrictMode --workers=1
```

The new normal-React Node suite is wired into `npm run test:rsc` separately from
the server-conditioned tests. Final actions assets are development bundles after
StrictMode. Existing TeaVM JSBody parser warnings remain; the runtime paths above
were exercised instead of treating compilation as proof.

## Remaining scope

The subsequent [native client props slice](native-client-props.md) adds a separate
typed contract for child/function/form slots with its own local evidence. The
data-only envelope and historical checks described above remain unchanged.

No new conformance feature-pair credit is added. The current envelope deliberately
does not represent native elements/children, server-function handles, promises,
files, arbitrary object graphs or opaque Java identities. The notes/postback
proof still uses its explicit native-reference props binding. Those values need
a typed codec/ownership extension with independent evidence, not a raw map or
automatic reflection. Upload policy, production streaming, deployment
compatibility, Spring integration and server-cache invalidation remain open.
