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
the Object library cache retained its timestamp, compile errors retained an
interactive app, deleted classes did not survive, and constants, generic calls
and class renaming updated correctly.

Recorded run on local macOS arm64 with JDK 25, Node 26 and Chrome: median
1,674.34 ms, p95 2,153.95 ms, maximum 2,750.38 ms. **The one-second starter
target was not met and remains open.** This is warm Java/JX update evidence,
not cold startup, CSS, Todo or the planned 100-component timing matrix.
Raw samples are emitted as `java-timings.json` and retained by Verify.

Two earlier worker experiments exceeded the 240-second test bound. Profiling
showed repeated cache misses for substituted Java-library classes. The final
resource loader supplies real substitute resources and dates through TeaVM's
public substitution API; it does not suppress invalidation. The successful
100-update run also exercises this regression with a cache timestamp assertion.

JVM checks exercise frame bounds, timestamp preservation, changed bytecode dates
and cache removal on deletion. Compilation continues to use the existing mapped
JX diagnostics with annotation processors disabled. Custom generators, custom
compiler options and application resources retain an explicit Maven fallback.
The current Todo generator is in that fallback category. Full clean-build
differential and cross-editor qualification remain open.
