# Generated HTTP contracts and the Maven starter

Status: implemented locally, 1 December 2026; publication and full-stack development
coordination remain separate gates in the [approved plan](../approved-fast-dev-plan.md).

The first independent application uses three Maven modules. `contract` depends
only on the new `jx-http` annotation artifact, with no browser or Spring runtime.
`web` compiles generated asynchronous clients against JX's existing bounded HTTP
transport. `server` binds the synchronous contract to Spring MVC through generated
adapters, and packages the existing classified web artifact in its executable JAR.

`@HttpApi` marks a public top-level interface. Each `@Post` method declares one
literal path, one request record and one response record. The initial schema has
required String, boolean and exact 32-bit integer fields. The generator rejects
inheritance, generic interfaces, overloads, default methods, undeclared annotation
mappings and unsupported record shapes. Javac reads compiled symbols through the
same isolated file manager as record-codecs; it does not load application classes,
annotation processors or ambient javac plugins.

Each API fingerprint includes the protocol version, operation names, paths and
ordered record fields/types. The browser sends `X-JX-Schema`; Spring checks it
before reading the body or invoking the operation. A mismatch returns 409. Replies
contain the fingerprint and a typed value; a mismatched response becomes the
existing typed HTTP decode failure. No operation is retried automatically. A
browser task starts only when the caller invokes `start`; its cancellation handle
suppresses completion, but cannot undo work already performed by the server.

Generated server adapters read at most one MiB plus one sentinel byte. Malformed,
duplicate, missing, extra or wrongly typed fields return 400, an oversized body
returns 413, and invalid/oversized server results fail instead of manufacturing
success. Application validation and authorization remain server responsibilities.
The greeting is an explicitly public stateless example; it claims no authenticated
profile. Hosts retain their Spring error presentation and security policy.

The `http-apis` goal owns sources using the same bounded, hashed ownership ledger
as record-codecs. The persistent development worker independently generates
default browser clients in its private directory. Custom output options and
Spring generation are not accepted by the browser worker. Dependency changes
still invalidate the session rather than silently mixing contract generations.

`examples/fullstack-starter` is the canonical source tree embedded in the Maven
plugin. `jx:create` can run without a POM and changes only validated coordinates,
packages and the framework version. It validates the complete bounded template
inventory before writing a private sibling directory, then publishes with an
atomic move. Non-empty and symlink destinations are rejected. Generation invokes
no processes. The template's root build invokes `jx:setup` once, checks Java 25
and Node 22+, then installs the exact npm lockfile when tools or inputs change.
The Unix/Windows wrappers include the Maven distribution SHA-256 checksum, verified
against the upstream archive's SHA-512 before inclusion.

The external starter check invokes the packaged goal outside this checkout,
builds the generated application and runs its JAR from an otherwise empty folder
in Chrome. It currently uses the installed candidate Maven cache. Empty-cache
distribution, one-command development, supported Windows execution and public
artifact availability are separate qualifications, not inferred from that check.
