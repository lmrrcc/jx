# One-command Spring development evidence

Local implementation, 1 December 2026, on Java 25, Node 26.3.0 and Chrome 158.
`npm run test:spring-dev` generates an independent consumer outside this checkout,
then starts it with one root `jx:dev` command. Initial locked npm installation,
contract generation, compilation and frontend/backend readiness happen within that
command. The candidate Maven artifacts are already installed; this is not the
empty-cache distribution proof.

The browser check exercises the actual React counter and Spring greeting through
one origin. Static text, CSS and Java changes preserve state and the Spring PID.
A backend edit replaces the Spring process while the frontend version and input
draft remain. A syntax error keeps the old server usable. A Java main method that
fails only during executable startup proves rollback to the previous JAR.

A contract endpoint change with an invalid browser source proves that partial
Maven installation does not expose an incompatible client or server. Fixing the
source then commits the new pair, preserves the typed input draft, serves the new
endpoint, and rejects the old schema with 409. The test also checks unknown routes,
API ownership and foreign-Origin rejection. Separate starter integration tests
exercise activation, disabled production behavior, host override, controller
precedence, event streaming and stripped credentials through real HTTP.

The Java harness checks occupied-port rejection before bootstrap, normal shutdown,
port release and unexpected backend death. It asserts child disposal before any
test cleanup fallback. `target/spring-dev-proof.txt` identifies the retained
external logs. Verify and the local push gate both run this check.

The first browser run passed the frontend path but its restart probe rejected an
expected transient connection reset; the readiness assertion now polls for a new
positive PID. Module selection tests also exposed macOS temporary-path aliases;
selection now compares canonical reactor paths. Immediate restart exposed a port
preflight that incorrectly rejected lingering TCP connections; it now uses the
same address-reuse behavior as the actual listener while still rejecting occupied
ports. These are local implementation
results, not public release, authenticated-profile or cross-platform qualification.

The first full push gate exposed a test setup race: the text-only benchmark could
register its rebuild counter before the initial page's two-frame paint completed.
Its log showed 105 text publications and no new Java generation. The test now
waits for the initial hot-commit event before observing edits; compilation, DOM,
focus and zero-rebuild assertions remain intact.

The next gate exposed the same initial-event race in Todo qualification: all 35
Java generations passed state checks, but the first timing sample recorded version
1 (startup) while the compiler published version 2. All three measured fixtures
now wait for the initial hot-commit event before recording timing samples. The
focused Todo qualification passed with the version-to-timing assertion unchanged.

The PR Verify run passed; the separate push run exposed superseded compiler
attempts under Linux CI load. During a truncate/write save, text planning could
reject a source snapshot that had already changed, then start Java compilation
for that stale revision. The worker correctly discarded its output, but incurred
unnecessary compilation. The coordinator now rechecks the source fingerprint
before choosing a publication/build path. Qualification assertions remain unchanged.

Linux CI subsequently observed a real intermediate empty file during the text
benchmark's truncate/write operation. A complete source was written after the
50 ms structural debounce, so the coordinator correctly discarded a now-stale
compile. That input was not exclusively a text change. Measured text samples now
use atomic replacement from an unwatched staging file, retaining the zero-build,
zero-remount and DOM/focus assertions. The same test separately holds an empty
source until it is diagnosed and verifies last-good retention and recovery.
This makes the input boundary explicit rather than extending the debounce or
ignoring invalid/deleted source files.
