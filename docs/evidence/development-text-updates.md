# Development text latency

Local macOS arm64 / JDK 25 / Node 26 / Chrome run, 1 December 2026.
See [the text-update decision](../decisions/0011-development-text-updates.md) for
the exact eligible syntax, lifecycle, bounds and fallback behavior.

The classic React starter test performs five warm-up saves and 100 measured saves
of a static heading in `App.jx`. The clock starts before writing the file and ends
when the test process receives the browser's `jx:text-update` acknowledgement,
after the React commit and two animation frames. This uses one monotonic host
clock; the separately recorded browser duration is not subtracted from it.

Recorded warm samples: **47.61 ms median, 64.52 ms p95, 65.88 ms maximum**.
Two repeats measured 60.84 / 79.43 / 95.11 ms and 57.05 / 80.20 / 96.94 ms
median/p95/maximum, respectively. The latter ran as part of the full verification
suite. The 45 ms p95 target is not established. Earlier iterations measured 72.32 / 107.16
ms and 64.61 / 96.36 ms median/p95. Profiling found 18–26 ms spent reading dependency
JARs; the final text-data path uses the existing generation and leaves dependency
content validation on the compiler path. Machine load and frame scheduling affect
these observations; they are not a latency guarantee for every project.

The test proves the browser heading node, focused button and hook count survive
all 100 edits. It rejects checkpoint capture/disposal, asserts no compiler or
bundler calls, and checks that code/resource generation numbers remain unchanged.
It also verifies a newly opened tab sees the latest values from the unchanged
bundle, both tabs update independently, HTML-looking text remains text, rapid
saves converge, malformed markup retains the old app, and recovery works. A
subsequent Java event-handler change compiles and changes the counter increment.

The separate 100-generation test now edits a **Java expression** in the heading
so it continues to exercise javac, TeaVM, state checkpoints, errors, deletion,
constants, generics and renaming. Static-text measurements must not be presented
as arbitrary Java reload latency. Raw `text-timings.json` and `java-timings.json`
samples are emitted by `npm run test:hot` and retained by Verify.

JVM checks exercise structural exclusions (including Java helper inputs and
custom component children), bounded payloads, entity normalization, the compiling
development consumer, unchanged production output and mapped Java diagnostics.
