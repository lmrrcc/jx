# Persistent development compiler

The development coordinator uses Maven once to resolve a conventional browser
module and build its initial assets. In `jx.devMode=auto`, supported configurations
then use an isolated JDK 25 process and a Node/esbuild process. `fast` rejects an
unsupported configuration or worker failure; `maven` retains the full lifecycle
per edit. Auto fallback is logged with its reason. Custom generators (including
the current Todo codec generator), resources, compiler options and toolchains
remain on Maven. This is not yet a general replacement for Maven's lifecycle.

The JVM worker owns one JX compiler and javac file manager. Each request lowers
all module JX sources and compiles all module Java together once into a clean,
session-owned staging directory. Source-mapped diagnostics are retained. Successful
bytecode is reconciled into a separate class directory: identical bytes retain
their timestamps, and changed bytes produce an explicit set of class names to
invalidate. Cache validity depends on byte content, not filesystem timestamp
resolution. Deletion or a failed compilation clears the session's caches.

Each generation uses a new application classloader and a new TeaVM compiler from
the pinned 0.16.0 API. Development uses incremental compilation and fast dependency
analysis; production Maven settings are unchanged. No application classes are
loaded into the coordinator, and no old Java values are transferred into a new
browser generation. Existing typed checkpoint compatibility rules still apply.

The initial worker used a fresh TeaVMTool with disk caches, as specified in the
approved plan. It reached a measured starter p95 of 2.15 seconds. The user's
subsequent request to reduce that delay led to a narrower compiler integration:
`TeaVMBuilder` with `MemoryCachedClassReaderSource`, `InMemoryProgramCache` and
`InMemoryMethodNodeCache`, following TeaVM 0.16's own development server. These
are compiler metadata and serialized programs/ASTs; they contain no browser
application instances. TeaVM checks dependency invalidation for cached methods.
Changed physical and substituted logical class names are evicted together.

The worker owns the caches and uses them sequentially. Successful builds commit;
failed or cancelled builds discard pending entries and invalidate all caches.
Generation-specific providers and classloaders are released after every build.
To bound historical symbols retained during long editing sessions, all cache
tables are replaced after 256 successful generations, and on deletion or failure.
That periodic build pays the cold compiler cost. The 100-update browser test
checks actual reused-method counts alongside visible output and retained state.
This removes the disk-cache timestamp alias workaround entirely.

The integration uses TeaVM's public embedding API, which upstream documents as
unstable between versions. TeaVM stays pinned; an upgrade must rerun the cache
invalidation and browser tests. References: [embedding API](https://github.com/konsoletyper/teavm#embedding-teavm)
and the `org/teavm/devserver/CodeServlet.java` source in the
[0.16.0 source archive](https://repo.maven.apache.org/maven2/org/teavm/teavm-devserver/0.16.0/teavm-devserver-0.16.0-sources.jar).

JSON-line requests and replies have explicit record schemas and carry both the
workspace revision and configuration fingerprint. Frames are bounded, output logs
go to stderr, and requests time out. One synchronous request is active; saves
during compilation are coalesced into the newest filesystem revision. Superseded
results are never published. There is no retained request queue. Changes to
configuration or dependency content invalidate the worker; auto mode reports its
fallback, while fast mode requires restart rather than silently invoking Maven.

The Node worker owns one esbuild context. The initial React vendor bundle remains
shared; only the Java application bundle is rebuilt. The server publishes the
complete successful result atomically and uses its existing SSE/polling transport.
The coordinator owns worker termination and removes session files on shutdown.
The browser continues using its last valid generation on compilation failure.

This implements the CLI worker path. Unsaved editor buffers, general generated
sources, the complete timing matrix and broad latency qualification are separate
work. `npm run test:hot` exercises a compiling consumer, 100 Java updates, typed
state retention, failure recovery, deletion and constant/generic/rename changes.
