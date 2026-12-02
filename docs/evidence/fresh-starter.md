# Fresh generated-project qualification

`npm run test:fresh-starter` creates a project outside the framework checkout
using three consumer Maven operations: POM-free `create`, root `jx:dev`, and
`clean verify`. An additional offline rebuild verifies cache completeness;
the final JAR is then run with Java alone. This is an
isolated candidate distribution rehearsal. It does not claim that development
SNAPSHOT artifacts have been published to Maven Central.

The publisher's seed cache may be warm. The proof freezes an inventoried file
repository containing the ten required JX modules and parent, plus remotely
resolved third-party dependencies. Earlier locally installed consumer outputs
are excluded. SHA-256 inventories and strict checksums qualify the exact staged
candidate. Separate user/global settings mirror every consumer Maven repository
to this one file repository. Consumer Maven and npm caches initially do not
exist; no generated classes, application outputs or node_modules are copied.

Creation uses the canonical checksummed Maven Wrapper in a directory with no
POM. The generated project uses its own wrapper, dependency pins and npm lock.
Root development provisions browser tools automatically from the public npm
registry, then runs the existing real Spring/React browser journey: API calls,
frontend state retention, backend-only restart, compile/startup failure recovery,
schema conflict rejection and saved/unsaved contract repair. A second startup
uses the warm caches and must not reinstall unchanged npm tools. Both sessions
must stop their owned descendants and release the browser port.

Every resolved JAR/POM must match the original repository inventory and record
the file mirror as its sole remote origin. The eight artifacts built by this
generated reactor are accounted for separately: exclusively local installation,
authored POM identity, embedded project metadata and the production server's
exact web archive. Their hashes are retained and checked again after offline
verification. Unexpected files, altered dependencies, foreign origins and
disappearing local artifacts fail the proof. Positive and negative inventory
controls run with `java tools/VerifyFreshStarter.java --self-test`.

The first `clean verify` resolves its previously unused clean plugin from the
candidate mirror. A subsequent offline `clean verify` rebuilds the application.
Offline here applies to Maven; locked npm setup may still contact its registry.
The resulting executable JAR
must contain its generated Spring adapter and exclude browser and development
runtime dependencies. The proof copies only that JAR to an empty directory and
launches it with a cleared environment and PATH containing only the JDK's bin
directory. Three Chrome checks exercise the counter, real HTTP validation/retry,
cancellation and schema rejection. Its process must terminate on cleanup.

The rehearsal exposed a development configuration defect: child Maven
processes inherited the cache path but lost the parent's settings, profiles and
repository policy. `DevelopmentMaven` now captures those inputs and propagates
them to owned builds and frontend launch. Changes to settings or toolchain files
require an explicit session restart. A focused Maven request regression checks
copying, resolved-path precedence, profiles, offline/checksum behavior and
redacted diagnostics; the external mirror-only run exercises propagation.

An initial proof incorrectly compared the installed production web JAR with its
current target file after frontend startup had repackaged a hot-enabled JAR.
The corrected check uses local installation provenance and project metadata,
while retaining exact bytes for every resolved dependency and the packaged web
archive. It does not exempt application coordinates from inventory accounting.

Receipts, cold/warm timings, inventories and logs are retained under
`target/fresh-starter-reports/`; `target/fresh-starter-proof.txt` identifies the
external proof. Verify and the 24-step local push gate run the same check.
Java 25, Node 22+, npm, the Maven Wrapper distribution and Chrome are provisioned
toolchain prerequisites. This check does not establish fresh operating-system
installation, authenticated application deployment, or cross-platform parity.

## Executed local result

On 2 December 2026, macOS ARM64, Corretto 25.0.4.1, Node 26.3.0 and Chrome 158,
the complete proof passed: 660 resolved JAR/POMs matched the frozen mirror,
eight owned application artifacts passed separate provenance checks, the Spring
development browser journey passed, and all three standalone browser checks
passed. This run overlapped another verification workload; the following are
observed onboarding times, not latency budgets or isolated benchmark claims.

| Operation | Seconds |
| --- | ---: |
| Create from an empty Maven cache | 1.395 |
| Cold development readiness, including npm setup | 32.485 |
| Warm development readiness | 26.497 |
| First clean verify against candidate repository | 12.911 |
| Maven-offline clean verify | 14.390 |
| Standalone Java readiness | 1.947 |
