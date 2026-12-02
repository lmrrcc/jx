# Saved-source hot-reload qualification

Local implementation and focused qualification, 1 December 2026. This extends
[persistent compilation](persistent-hot-reload.md); it does not close the editor
buffer, arbitrary-generator, or final GA qualification tasks.

The combined source at `969cb75`, accepted through PR99 as `8b67e09`, passes all
17 hot-reload checks in the complete 25-step gate. Its 100-generation starter run
measures Java median/p95/max 496.30/612.27/996.91 ms and text-only
32.47/48.78/60.06 ms. Collected heap grows from 7,684,328 to 9,981,840 bytes, with
60 DOM nodes and three scripts before and after. The separate loaded-machine
matrix measures Java p95 1,906.94/1,244.48/5,078.33 ms and CSS p95
168.12/353.20/533.15 ms for Counter/Todo/100 components. Reported completion loads
are approximately 23, 24 and 100 on the same ten-CPU M5 host. Those missed budgets
remain open; neither state correctness nor the faster starter profile closes
them. The lower-load 1 December measurements below remain historical evidence,
not qualification of every later combined source or workstation condition.

`npm run test:hot` now measures Counter, Todo and a fixture with 100 distinct
stateful component types. Each Java and CSS category has five warm-up saves and
30 measured saves. Java edits change expressions and therefore require javac,
TeaVM and bundling. CSS never increments the compiled generation or replaces
the focused DOM node. Cold server/worker startup plus the first painted view is
reported separately; these runs use the already installed Maven/npm caches.

The host's monotonic clock measures save start through the browser acknowledgement
after two animation frames. Browser restore/visible durations use their own
clock and are not subtracted from host times. Compiler timings carry the source
revision and published version, with scan, quiet interval, Java, TeaVM, bundle
and publication durations. TeaVM additionally reports setup, dependency analysis,
compilation, source maps and cache commit. The scan duration is not a claim to
measure the entire interval between an editor save and its detection.

The latest focused matrix used macOS Darwin 25.5 arm64, Apple M5/10 CPUs,
Corretto 25.0.4.1, Node 26.3.0 and Chrome 158.0.8127.37. Load averages at sample
completion were approximately 5–6.6. Times below are milliseconds:

| Fixture | Java median / p95 / max | CSS median / p95 / max | Cold visible |
| --- | --- | --- | --- |
| Counter | 396.54 / 1131.23 / 1169.74 | 79.49 / 107.24 / 120.78 | 7024.66 |
| Todo | 462.27 / 527.38 / 576.63 | 93.02 / 94.49 / 95.25 | 8086.67 |
| 100 components | 610.45 / 728.05 / 806.51 | 125.72 / 143.03 / 176.76 | 8040.73 |

Todo and 100 components meet their proposed 2-second Java p95 in this run;
all three meet the 200-ms CSS p95. Counter misses its proposed 1-second p95.
The separate 100-update starter run measured 919.62 / 1413.25 / 2864.72 ms before
the reconnect fix. A reliable starter budget therefore remains open. Earlier
loaded-machine runs also exceeded budgets; this is not a guarantee for every
workstation. Targets are reported with `targetMet`, rather than being silently
treated as passing because the functional assertions pass.

The qualification exposed and repaired three concrete problems:

- Todo's framework codec generator previously forced Maven fallback. The worker
  now uses the same generator in private session output. Custom generators and
  custom codec output configurations remain unsupported in fast mode.
- Hook syntax passes repeatedly opened JDK release-library data for each source.
  They now use the existing JDK-only syntax manager, while real typechecking
  retains `--release 25` and the application classpath. A throwing ambient javac
  plugin proves projection, hook placement and hook signatures remain isolated.
- The server's periodic SSE rotation left a native reconnect gap of 3003.2 ms,
  causing one-second polling delays. The browser regression now measures 53.5 ms.
  A single owned reconnect timer backs off during outages; page hide aborts
  polling and closes the stream, and persisted page show resumes updates.

State checks retain independent counters, Todo's unsaved draft and selection,
the URL and loaded records without replaying HTTP. Todo's HTTP responses are
controlled test-boundary fixtures; real backend integration is covered elsewhere.
Six saved-source cases compare the persistent worker against actual Maven
`clean package` output: constants, generic bounds, rename, deletion, a mapped
JX error, and recovery. Successful clean artifacts execute in a second browser
page; both paths report the corresponding source errors on invalid inputs.

The 100-update starter test collects browser garbage before and after its
measured interval. Heap use went from 6,956,092 to 9,073,520 bytes; DOM nodes
stayed at 60 and script elements at 3. The regression permits at most 32 MiB of
collected heap growth, 50 additional nodes and one additional script over that
bounded scenario. Worker samples verify the configured 768 MiB heap ceiling.
A JVM test performs 257 actual TeaVM generations, executes emitted JavaScript
around the 256-generation cache rollover, then checks a deletion reset. These
are bounded scenarios, not proof of indefinite leak freedom or of a React
checkpoint transition exactly at every periodic cache reset.

Raw `qualification-timings.json`, `java-timings.json` and
`reconnect-timings.json` reports are attached by Playwright and retained by Verify.
The focused selector is `npm run test:hot -- --grep 'qualification:'`; use Node
22 or newer. The ordinary full test also retains the 100 Java/text/resource
update checks and the existing runtime rejection and recovery tests.
