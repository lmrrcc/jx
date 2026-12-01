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
their timestamps, changed bytes must be newer than the last TeaVM cache write,
and deletion or a failed compilation clears the session's cache. If the filesystem
cannot represent a sufficiently new timestamp, the cache is cleared too.

Each generation uses a new application classloader and a new TeaVMTool from the
pinned 0.16.0 API. Development uses incremental compilation and fast dependency
analysis; production Maven settings are unchanged. No application classes are
loaded into the coordinator, and no old Java values are transferred into a new
browser generation. Existing typed checkpoint compatibility rules still apply.

TeaVM 0.16's renamed-class timestamp lookup requests the logical JVM resource
name, which may not exist in the browser class library. The development resource
loader uses TeaVM's public substitution mapping to resolve that name to the actual
substitute class resource and its real JAR timestamp. This supplies both actual
bytes and actual dates, not a fabricated cache-valid flag. JVM class loading is
unchanged. The 100-update test checks that the unchanged Object library cache
entry retains its timestamp while application text updates visibly.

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
