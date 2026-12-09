# 0012 — One owned Spring development session

Status: implemented locally, 1 December 2026; publication and platform qualification
remain separate gates. Follows [the generated contract decision](0011-generated-http-starter.md).

The root Maven `jx:dev` goal selects the declared contract, web and server reactor
modules. One initial install builds the consumer with its own wrappers and locked
tools. Spring owns the loopback browser origin; an independently bound frontend
owns the persistent compiler, bundler, immutable assets and browser update stream.
The optional Spring starter proxies only development/static requests after normal
MVC controllers and before classpath resources. `/api/` remains on Spring and
unknown extensionless routes remain 404. Known client routes explicitly forward to
the index. Security filters keep their ordinary authority.

UI changes never trigger a backend build. Backend changes run only the server
package lifecycle while the old executable remains active. A successful candidate
is copied into the session's private directory; the old process stops and the new
one binds the same port. Failed executable startup restores the previous copy.
Startup has no deadline: the coordinator waits until the backend's development
endpoint answers, its process exits, the endpoint is missing, or newer sources
are saved. A backend that hangs without exiting waits for a corrected save or
Ctrl+C. The starter's development handler stops first in Spring's lifecycle and
closes its proxied event streams, so graceful shutdown is not held open by them;
while stopped it answers 503, including on the readiness endpoint.
The copy avoids replacing a running classloader's JAR. At most two executable
copies are retained. A short connection gap is expected during a restart.

Contract changes use a versioned parent/frontend process pipe with monotone
request ids, one outstanding request and one prepared generation. PAUSE stops
compilation after the current operation while immutable published assets remain.
The root install regenerates clients and adapters. PREPARE opens fresh workers
against the new dependency bytes and compiles into private output. After the new
backend passes readiness, COMMIT checks the requested frontend revision again and
publishes it through the existing typed checkpoint protocol. Source changes during
the build/startup discard the candidate. Failed stages keep the prior application;
the next save retries the coordinated path, even after a partial Maven install.
Wire schema checks reject stale mutations before application code executes. No
mutation is replayed. This is a coordinated development handoff, not a distributed
transaction over already-running requests.

The watcher coalesces to the latest source snapshot, one build at a time. POM,
wrapper and npm configuration changes require a full session restart rather than
reusing a stale Maven model. Unexpected owned process death fails the session;
normal shutdown closes all owned descendants. There is no network control endpoint
in this slice. Editor buffer transport is a separate extension of the development
service, not an additional compiler implementation.

The Spring proxy is opt-in through `jx.development.frontend-origin`, accepts only
an HTTP IPv4 loopback origin with an explicit port, and rejects foreign Host and
Origin headers. It forwards neither browser cookies nor authorization. It admits
GET/HEAD, at most 12 active requests and eight event streams, bounds responses to
32 MiB and 40 seconds, and closes outstanding bodies on disposal. It does not
activate for ordinary packaged startup. Hosts may replace its named
`jxDevelopmentAssets` bean or exclude `JxDevelopmentAutoConfiguration`. The root
servlet context is required. The JX BOM aligns framework dependency versions;
the starter's Spring dependencies stay outside the browser/core modules.

The [external browser proof](../evidence/spring-development.md) exercises the real
generated project and lifecycle. Authenticated session/CSRF coordination, context
prefixes, browser/platform breadth and public artifact distribution remain outside
this bounded proof.
