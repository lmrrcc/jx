# 0013 — Shared editor snapshots for development

Status: implemented locally, 2 December 2026. Follows the
[persistent worker](0010-persistent-development-worker.md) and
[Spring session](0012-spring-development-session.md) decisions.

The running Maven development session remains the owner of compiler workers,
bundler, published generations and browser checkpoints. Editors send immutable
source snapshots to that session. IntelliJ and TurboJ use the `jx-development`
Java SDK directly; VS Code uses the same SDK through the bundled language server's
`jx/devProject` and `jx/devPreview` requests. Opening a document or requesting Java
completion does not start Maven or acquire preview ownership. Each editor requires
an explicit preview action in a trusted project. Native Java analysis continues
through the editor's existing engine.

The module exposes a private IPv4 loopback endpoint and an owner-only descriptor
at `target/jx/editor-session.json`. The descriptor includes a random capability,
session identity, module URI and process identity. Clients validate its owner,
permissions, canonical module and live process. HTTP rejects browser Origin
headers, unexpected Hosts, non-POST methods and missing capabilities. Secrets
stay inside the Java transport; LSP replies and logs contain no capability or
owner token. A file lock prevents two frontends from replacing one descriptor.
This boundary isolates other OS users and browser pages, not hostile code already
running as the same OS user.

Protocol 1 uses explicit CLAIM, REPLACE, STATUS and RELEASE. One editor owns a
module for a renewable 30-second lease. A second owner receives a conflict. Each
REPLACE is a complete set of dirty frontend buffers with increasing batch revision
and per-document versions. Omitted paths use saved files; an empty string is an
empty file, not a deletion. Paths are limited to Java, JX and CSS under their
conventional frontend source roots. New Java/JX buffers are supported once they
have a module-relative path. Contract, backend, configuration, rename and delete
changes still require saving. RELEASE or lease expiry restores current saved
sources without changing authored files.

The service freezes ordinary Java and lowered JX together before javac. Java
helpers in an unsaved batch therefore have the same semantics as that batch's
components. TeaVM and esbuild consume only owned generated output. CSS overlays
are materialized in an owned temporary asset tree, never in application sources.
Source hashes and editor revisions reject superseded work before publication.
Failures retain the last good browser generation. Typed hook checkpoints retain
compatible state; no old TeaVM object crosses into a new generation.

Diagnostics carry module-relative paths and UTF-16 spans, accepted/completed
revisions and a source fingerprint. Editors compare the completed revision and
every submitted document version before display, clear preview diagnostics on
edits and keep native Java diagnostics separate. UI threads capture documents;
transport, project discovery and compilation run off the UI thread. Adapters
coalesce edits on a 100 ms tick and poll completion every 400 ms. These scheduling
choices are not a claim of sub-45 ms unsaved preview latency.

Bounds are explicit: 64 buffers, 1 Mi UTF-16 units per buffer, 4 MiB aggregate
UTF-8 source, 8 MiB request, 512 KiB response, 100 diagnostics, four transport
threads with eight queued requests, and five-second client deadlines. The gateway
has one worker, eight queued calls and at most four owned module clients. Disposal
cancels pending transport; an unreleased lease expires. The compiler's complete
source snapshot is bounded to 16 MiB. Existing compiler cache and generation
limits remain in force.

Spring coordination pauses this same frontend. PREPARE compiles its current
editor snapshot against regenerated contract artifacts. COMMIT checks that the
snapshot is still current before publishing. A failed preparation can be retried
by changing only an unsaved frontend buffer; the root observes the frontend
fingerprint through the private process pipe. Backend/contract authority still
belongs to saved Maven sources.

See [editor qualification](../evidence/editor-development.md) for executed checks,
supported builds and remaining platform and performance qualification.
