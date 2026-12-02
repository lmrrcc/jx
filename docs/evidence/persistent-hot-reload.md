# Persistent Java/JX hot reload

Local implementation, 1 December 2026; not a claim that the full ST/HR roadmap is complete.
See [the worker decision](../decisions/0010-persistent-development-worker.md) for
supported configurations, ownership and invalidation rules.

The real Chrome test in `tests/hot-reload/hot.spec.js` runs the classic React
starter through `.jx → javac → TeaVM → esbuild → React`. It requires `jx.devMode=fast`,
waits for worker readiness, warms up with five source edits, then measures 100
further source edits using the test process's monotonic clock from save start to
the browser's committed-update event. Each update verifies the new heading and
the retained hook count. It checks that only one Maven build (bootstrap) ran,
the unchanged compiler programs were reused, compile errors retained an
interactive app, deleted classes did not survive, and constants, generic calls
and class renaming updated correctly.

Initial disk-cache worker run on local macOS arm64 with JDK 25, Node 26 and Chrome: median
1,674.34 ms, p95 2,153.95 ms, maximum 2,750.38 ms.

The subsequent in-memory compiler run measured median **1,009.25 ms**, p95
**1,390.41 ms**, maximum **2,000.44 ms** over 100 warm updates. The machine's
load averages immediately afterwards were 19.99 / 13.76 / 15.04 on 10 active
CPUs; these are observed local runs, not a controlled hardware benchmark.
Every measured heading change recompiled 14 methods, versus 2,046 at warm-up.
**The one-second starter p95 target was not met and remains open.** This is warm
Java/JX update evidence, not cold startup, CSS, Todo, the periodic 256-generation
cache reset, or the planned 100-component timing matrix.
Raw samples are emitted as `java-timings.json` and retained by Verify.

A subsequent full-gate run of this compiler implementation measured 435.23 ms
median, 484.29 ms p95 and 1,264.02 ms maximum, meeting the starter threshold in
that run. The separate [text-data path](development-text-updates.md) now measures
static markup independently; this compiler test uses Java expressions to ensure
each measured save still generates bytecode and a new TeaVM bundle.
A later full-suite run with development text instrumentation measured 995.50 ms
median, 1,414.33 ms p95 and 1,555.21 ms maximum. The earlier sub-second result is
not a stable latency guarantee; these runs do not isolate machine load from the
effect of instrumentation.

Two earlier disk-cache experiments exceeded the 240-second test bound. Profiling
showed repeated cache misses for substituted Java-library classes. A resource
alias correction fixed that issue, but the disk-cache worker still missed the
latency target. The current worker instead retains TeaVM compiler metadata in
memory and invalidates changed class names from byte comparisons. Its 100-update
test checks that each ordinary heading edit recompiles fewer than one tenth of
the methods compiled during warm-up. Failure, deletion, constants, generics and
renaming still exercise invalidation. A rejected runtime generation's diagnostic
also remains visible after a subsequent resource update.

JVM checks exercise frame bounds, timestamp preservation for identical bytes,
changed-byte detection even at equal timestamps, and deletion reporting.
Compilation continues to use the existing mapped
JX diagnostics with annotation processors disabled. Custom generators, custom
compiler options and application resources retain an explicit Maven fallback.
Todo's default record-codec execution is now supported in the persistent worker;
custom generator configurations still fall back. The subsequent
[qualification slice](hot-reload-qualification.md) adds Counter/Todo/100-component
measurements, clean-Maven comparisons and cache-rollover checks. Cross-editor
qualification and a reliable starter latency budget remain open.
