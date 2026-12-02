# Generated starter evidence

Local implementation, 1 December 2026. The canonical
[full-stack example](../../examples/fullstack-starter/README.md) is bundled into
the Maven plugin; unit tests compare the generated identity template with its
authored bytes and validate renamed reactor coordinates and packages.

`npm run test:starter` invokes the actual packaged `create` goal with no POM in a
temporary directory outside the checkout. It checks that creation installed no
tools and produced no build output, rejects a second invocation on the non-empty
destination, and builds the result with its own Maven wrapper and npm lockfile.
The build runs the generated Spring adapter through real HTTP, covering valid
responses, schema conflicts, missing/wrong/extra/duplicate fields, trailing JSON,
oversized payloads and application validation. A counting test adapter verifies
that schema and wire errors do not invoke application logic.

The resulting executable JAR is copied into a directory containing only that
JAR. Chrome runs the React counter and real greeting API, validation/retry,
loading/cancellation and response-schema rejection. Missing API/asset/configuration
paths retain 404 responses. The proof checks that browser runtime dependencies
are absent from the server package and that owned processes terminate.

The first external run exposed Maven JAR packaging's default exclusion of the
template `.gitignore`; unit tests on the classes directory had passed. The fixed
packaging configuration includes the canonical inventory, and the subsequent
external build, all three Chrome tests and counting server assertions passed.
The complete external check is included in both Verify and the 22-step push gate.

Compiler tests additionally cover deterministic fingerprints, path and field
changes, the String/boolean/int codec declarations, rejected overloads and unsafe
paths, and throwing application initializers. Existing ambient-javac-plugin
isolation and generated-source ownership tests exercise the shared infrastructure.

The local run uses Java 25, Node 26.3.0, Chrome 158 and the installed candidate
Maven cache. It does not establish empty-cache artifact distribution or public
publication. The [HTTP/starter decision](../decisions/0011-generated-http-starter.md)
records contract and platform limits. `target/starter-proof.txt` records the
retained external proof directory; the build and startup logs remain there.
