# Maven builds and development

Use JDK 25 and the checked-in Maven 3.9.11 wrapper. Browser assets require the root
lockfile's React, React DOM, and esbuild packages, installed with Node 22 or later
and `npm ci`. Generated starters explicitly bind `jx:setup` to provision their
own locked browser tools. The plugin does not publish artifacts.
The `dev.jx:0.1.0-SNAPSHOT` artifacts are built locally; they are not
available from Maven Central.

To create the canonical full-stack starter using installed candidate artifacts,
run Maven outside an existing project:

```sh
mvn -B dev.jx:jx-maven-plugin:0.1.0-SNAPSHOT:create -DgroupId=com.example -DartifactId=my-app -Djx.template=spring
cd my-app
./mvnw package
```

Use your configured candidate repository or `-Dmaven.repo.local=/absolute/cache`
until public artifacts are available. Initial creation needs Maven; the generated
project includes Unix and Windows wrappers. `-Dpackage=com.example.app` overrides
the default Java package, and `-Djx.directory=/path/to/my-app` selects the destination
itself. The parent must exist; the destination must be absent or empty and cannot
be a symlink. Generation runs no commands. The root build checks JDK 25/Node 22+,
performs locked npm setup and runs real HTTP tests before packaging the executable
`server/target/my-app-server-1.0.0-SNAPSHOT.jar`. The public greeting lives at
`/api-demo`; the home retains the classic React example. See the
[contract decision](decisions/0011-generated-http-starter.md) and
[consumer evidence](evidence/generated-starter.md). The
[fresh-project rehearsal](evidence/fresh-starter.md) verifies empty consumer
caches against a frozen candidate repository; public publication remains separate.

For the generated reactor, run `./mvnw jx:dev` at its root. Spring serves both the
UI and API at `http://127.0.0.1:4173`; `-Djx.port=4180` selects another port.
The root properties `jx.contractModule`, `jx.webModule` and `jx.serverModule`
select three distinct loaded reactor modules. Initial startup runs the root
`install` lifecycle and resolves the frontend independently against those
artifacts. UI edits use persistent workers. Backend saves run only the server's
`package` lifecycle, leaving the browser generation intact. Contract saves pause
frontend publication, build the reactor, prepare a fresh private frontend, start
the new backend and publish the compatible browser generation. Failed builds
retain the old app; failed startup restores the old executable JAR. Startup is
not time-limited: a backend that hangs without exiting stays pending until a
corrected save or Ctrl+C. The server
can be briefly unavailable during a restart, and API mutations are never replayed.

The session stops its Maven, Java and Node processes together. Owned Maven
processes inherit the resolved local repository, user/global settings and
toolchains, active/deactivated profiles, user properties, offline mode and
checksum/snapshot policy. Settings and toolchain paths are resolved before
changing module directories; their contents and property values are not logged
by the coordinator. Project POM, npm lockfile, wrapper, Maven settings or
toolchain configuration changes require restarting the session. The
optional `jx-spring-boot-starter` enables its asset handler only when the
coordinator supplies `jx.development.frontend-origin`. Application controllers
and security filters retain precedence; `/api/` stays on Spring. The root servlet
context is the currently supported profile. See the
[development decision](decisions/0012-spring-development-session.md) and
[browser evidence](evidence/spring-development.md).

For the standalone Counter example, from the repository root:

```sh
npm ci
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl jx-maven-plugin,jx-react -am install
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -f examples/counter-app/pom.xml package
npm run test:counter
```

The scoped install, counter package, and Chrome browser test have been executed
successfully. The counter test launches the Maven development goal and verifies
component state, parent rerenders, queued updates, remounting, and interaction
with networking disabled. The npm prerequisite uses the existing lockfile; Chrome
is the configured browser for this test.

See the full [counter POM](../examples/counter-app/pom.xml) for a reproducible
consumer configuration. It explicitly binds these plugin goals:

| Goal | Default lifecycle phase | Purpose |
| --- | --- | --- |
| generate | generate-sources | Compile src/main/jx; register generated production Java |
| check | process-sources | javac validation with original-source diagnostics |
| generate-test | generate-test-sources | Compile src/test/jx using production component metadata |
| check-test | process-test-sources | Validate production/test Java with test classpath |
| record-codecs | generate-sources | Generate browser JSON codecs from selected compiled dependency records |
| http-apis | generate-sources | Generate browser clients/codecs or Spring adapters from compiled @HttpApi contracts |
| create | Explicit command only, no POM required | Atomically create the canonical independent Spring starter |
| setup | validate | Check the template toolchain and install exact locked npm dependencies when needed |
| browser | prepare-package | Bundle TeaVM's ES module and copy web assets |
| web-jar | prepare-package | Attach the built site as a resource-only web classifier JAR |
| dev | Explicit command only | Rebuild, serve loopback assets, and preserve compatible browser state |

A minimal plugin execution configuration is:

```xml
<plugin>
  <groupId>dev.jx</groupId>
  <artifactId>jx-maven-plugin</artifactId>
  <version>0.1.0-SNAPSHOT</version>
  <executions>
    <execution><id>jx-main</id><goals><goal>generate</goal></goals></execution>
    <execution><id>jx-check</id><goals><goal>check</goal></goals></execution>
    <execution><id>jx-tests</id><goals><goal>generate-test</goal></goals></execution>
    <execution><id>jx-check-tests</id><goals><goal>check-test</goal></goals></execution>
    <execution><id>jx-browser</id><goals><goal>browser</goal></goals></execution>
  </executions>
</plugin>
```

Normal Maven compilation compiles the generated Java. Configure TeaVM 0.16.0
`compile` at `process-classes`, with the application's Java main class,
`targetType=JAVASCRIPT`, `jsModuleType=ES2015`,
`targetDirectory=${project.build.directory}/browser`, and
`targetFileName=application.js`. The browser goal generates the framework's
small main-function bootstrap and bundles it with the locked React runtime.
Application behavior requires no authored JavaScript.

To embed a browser site in a Spring application, bind `web-jar` after `browser`.
The [Todo POM](../examples/todo-app/pom.xml) binds TeaVM first and browser/web-jar
next at `process-classes`, making the attached artifact available to downstream
reactor tests. The backend's runtime dependency selects classifier `web` and
excludes every transitive dependency from the browser module. Spring serves the
archive's `META-INF/resources` using its ordinary classpath resource handler;
no filesystem site location is needed. `web-jar` excludes source maps, source and
class files and dot files, rejects symlinks/noncanonical names, and recreates the
archive so removed assets do not survive. Keep the site directory immutable while
the goal runs. See the [empty-directory proof](evidence/packaged-spring-todo.md).

## Shared record codecs

Put portable response records in a dependency JAR and select them in the browser
module. The shared artifact needs no JX, browser, Spring or Jackson dependency:

```xml
<execution>
  <id>todo-contract</id>
  <goals><goal>record-codecs</goal></goals>
  <configuration><contractTypes>
    <contractType>jx.example.contract.Todo</contractType>
  </contractTypes></configuration>
</execution>
```

`TodoJson.decode(Json)` and `TodoJson.encode(Todo)` are generated beside the
record's package in `target/generated-sources/jx-contracts`. javac reads dependency
class symbols without loading the application or running processors. The initial
subset is public top-level non-generic records with required `String`, `boolean`
and `int` fields, using exact component names. Unknown fields in incoming JSON
are ignored; missing/null/wrong-type required fields fail. Custom retained
annotations and other types fail generation rather than being interpreted as
Jackson policy. Actual server serialization must match this subset, as the
[Todo proof](evidence/shared-todo-contract.md) verifies through real HTTP.

The bounded, hashed ownership manifest is stored under `target/jx/contracts`.
Removing a selected type deletes only owned generated sources/classes. Unknown
or manually edited output is preserved with an explicit failure. This goal does
not generate request DTOs, server endpoints, async clients or compatibility rules.
### Generated class checkpoint registry

Opt into a neutral browser entry with the project property
`jx.browserMainClass=com.example.Main`, and set TeaVM's `mainClass` to
`jx.generated.BrowserEntry`. The existing `generate` goal writes/registers
`target/generated-sources/jx-bootstrap` and discovers checkpoint declarations in
this module's `.jx` class components:

```java
public static final ClassComponentType.Checkpoint<Model> stateCheckpoint =
    new ClassComponentType.Checkpoint<>("counter:1", new CounterStateCodec());
```

The field must be public, static, final, initialized, and parameterized with the
class's exact nested state record. The generated `JX` descriptor uses its signature
and codec; the generated registry references that same descriptor. Normal and Pure
classes are supported. A codec remains an explicit pure Java implementation; no
arbitrary state serializer or reflective classpath scanner is introduced.

For checkpointed descriptors from ordinary Java or a dependency JAR, add their
qualified public static field names to the plugin configuration:

```xml
<configuration>
  <browserCheckpointDescriptors>
    <browserCheckpointDescriptor>com.example.library.Types.COUNTER</browserCheckpointDescriptor>
  </browserCheckpointDescriptors>
</configuration>
```

These references are typechecked by javac. They must identify the exact descriptors
the application renders. Duplicate declarations and more than 4,096 entries fail.
Only source-declared opt-ins are discovered automatically; importing a JAR alone
does not qualify its entire dynamic component graph.

The generated TeaVM entry has no application initializer. The candidate export
validates captured class state before the old root is disposed. A missing identity,
throwing decoder or schema-invalid decoded value rejects the replacement, keeping
the current UI interactive. Normal startup calls the configured Java main, and
normal restoration decodes again in the candidate generation. Component static
initializers and codecs must be pure and independent of application startup: this
is not a sandbox for arbitrary user code. Hidden/abandoned class updates and late
incoming owners retain their existing explicit limits.

The [compiling consumer](../tests/checkpoint-authoring/pom.xml) and
[qualification record](evidence/class-checkpoint-authoring.md) demonstrate actual
Maven saves, independent TeaVM generations, rejection before application
initialization, and recovery. Removing `jx.browserMainClass` removes only owned
bootstrap outputs; restore TeaVM's `mainClass` to your application main as well.

The persistent development worker regenerates the neutral entry from each source
snapshot when `jx.browserMainClass` selects it. Explicit dependency descriptor
lists use Maven mode because they require custom plugin configuration. A change
to the project configuration requires restarting the development session.

## Files and incremental behavior

| Input/output | Default path |
| --- | --- |
| Production JX | src/main/jx |
| Test JX | src/test/jx |
| Generated production Java | target/generated-sources/jx |
| Generated test Java | target/generated-test-sources/jx |
| Optional neutral TeaVM entry and class registry | target/generated-sources/jx-bootstrap |
| Maps, output ownership, check-only classes | target/jx/main and target/jx/test |
| TeaVM JavaScript and Java source maps | target/browser |
| HTML/CSS/static assets | src/main/web |
| Bundled application and copied assets | target/site |
| Framework bootstrap, bundler metadata | target/jx/browser |
| Development assets and metadata | target/jx/dev-site and target/jx/dev-browser |

Declared Java packages determine generated output paths. Each invocation reads and
reanalyzes the complete source batch, so component signature edits are propagated.
It only rewrites Java/maps whose content changed. `check` reads the current Maven
classpath on each invocation and does not reuse semantic results across builds.

Ownership manifests record generated Java and declared top-level types. Removing
or renaming a source removes only its owned Java/map files. Editing/deleting a
source removes its old classes, including nested and auxiliary classes. Cleanup
inspects classfile SourceFile metadata so an unrelated top-level class with a
dollar sign in its name is preserved. Missing class ownership metadata fails with
a clean-build instruction; it does not guess which file to delete.

Unowned files are preserved. A collision with an unowned generated Java or web
asset fails explicitly. Source-generation path traversal and output symlinks are
rejected. Generated output directories belong to one Maven module; sharing them
between modules is unsupported. There is no cross-module mutable plugin cache.

Static assets have their own manifest; removed assets are removed from the site
directory. `application.js` and `application.js.map` are reserved bundle outputs.
The browser goal resolves the nearest ancestor package-lock.json and installed
esbuild. It uses the lockfile's existing installation, without network downloads.

This is deterministic regeneration with selective writes, not a complete dependency
incremental compiler. Use a normal Maven `clean package` after changing Java build
options, processors, module structure, or external generators if stale output
from those tools is possible. TeaVM and esbuild rebuild through their configured
lifecycle on each package. The development client migrates compatible committed
state into the new Java generation; see [the runtime contract](runtime.md).

The compiler/plugin regression tests run real javac compilation and exercise
repeated builds, source edits, nested-class removal, rename/deletion, malformed
input, test-source indexing, output ownership, same-size/same-timestamp watch
changes, and the HTTP serving boundary.

## Development loop

After the local artifact install and npm setup:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -f examples/counter-app/pom.xml \
  dev.jx:jx-maven-plugin:0.1.0-SNAPSHOT:dev
```

Open http://127.0.0.1:4173. The goal performs an initial package build and watches
`src`, `browser`, `public`, and `pom.xml` in the selected module.
Saving Java, JX, or assets triggers a debounced rebuild. Successful builds replace
the Java application while retaining compatible counters, controlled inputs, and
explicitly coded application models. The browser document and URL remain in
place; CSS, focus, text selection, and scroll update with the application. Effects
clean up and restart. Failed builds print original-source diagnostics and leave
the last successful application interactive. Fixing and saving retries
automatically. Ctrl+C stops the server and its active Maven child.

Scalar hook values are automatic. Records, collections, and Elm stores need a
typed `StateCodec`; the Todo application demonstrates this. Changed hook structure,
codec schema, or unsupported external custom hooks reset affected state with a
development notice. Uncontrolled DOM state and arbitrary service objects are not
checkpointed. This is state migration across rebuilt Java bundles, with deliberate
effect remounting; see [the decision](decisions/0003-state-preserving-development.md).

Development builds share a single React vendor bundle and use removable scripts
for new Java generations. Restart development and reload the page after changing
React or other vendor dependencies, or changing the HTML document shell (including
adding/removing stylesheet links). Existing stylesheets refresh on every update.
Production `package` emits the normal bundle without the client or development
bootstrap. Development writes `target/jx/dev-site`, leaving packaged `target/site`
assets intact for a separately running backend. Do not serve development output
as a production artifact.

### Development runtime attestation

A browser entry point using this JX runtime automatically makes the framework's
`HotRuntime` class reachable. TeaVM exports it as `JxHotRuntime`; no additional
application annotation or method is required. Its one `protocolN` export name
and the runtime's initialization check derive from the same Java version constant.
The bootstrap validates that marker without calling it: invoking an exported Java
wrapper can initialize the TeaVM application's entry class before `main`.

The development bootstrap imports the attestation from the actual compiled
JavaScript, rather than inferring compatibility from the Maven plugin version.
An old main-only module fails bundling with a missing `JxHotRuntime` export; the
last published application remains live. A compiled runtime advertising another
protocol is rejected during candidate evaluation, before capture or disposal.
Rebuild the application with the matching JX runtime and reload the development
page when migrating from an older protocol. Do not copy a JavaScript version
constant into an old bundle.

Ordinary production builds still import only `main` and do not activate hot
replacement. This uses TeaVM's documented
[JavaScript module exports](https://www.teavm.org/docs/runtime/js-modules.html).

Useful properties:

| Property | Default / behavior |
| --- | --- |
| jx.port | 4173; loopback binding only |
| jx.devMode | auto; persistent workers for supported conventional browser modules, explicit Maven fallback otherwise. fast requires worker support; maven forces the full lifecycle. |
| jx.apiOrigin | Optional loopback HTTP backend, e.g. http://127.0.0.1:8181; forwards /api/ only |
| jx.apiSessionCookie | Optional single session cookie name; requires apiOrigin; enables bounded CSRF header and validated relative Location forwarding |
| jx.browserDirectory | target/jx/dev-site for dev; target/site for package |
| jx.buildGoal | package; verify is also accepted |
| jx.buildTimeoutSeconds | 180, allowed range 10–1800 |
| jx.mavenExecutable | Find Maven Wrapper in project or ancestor |
| jx.compiledJavaScript | target/browser/application.js |
| jx.webDirectory | src/main/web |
| jx.nodeExecutable | node, when the installed esbuild launcher requires Node |
| jx.sourceDirectory / jx.testSourceDirectory | Conventional JX input roots |
| jx.outputDirectory / jx.testOutputDirectory | Conventional generated Java roots |
| jx.browserMainClass | Optional Java application main; enables generated `jx.generated.BrowserEntry` |
| jx.browserBootstrapDirectory | target/generated-sources/jx-bootstrap; owned by one module |

The persistent worker supports the framework's single `record-codecs` execution
with its default output directories, including Todo's dependency records. It
generates private codec sources once per resolved session and compiles those
alongside application sources. Custom generators and codec output configuration
retain an explicit Maven fallback. `web-jar` runs during bootstrap packaging.
See [hot-reload qualification](evidence/hot-reload-qualification.md) for the
measured Counter, Todo and 100-component profiles and their remaining limits.

Additional watch directories can be listed in the plugin's `watchDirectories`
configuration. Watch inputs are bounded to 10,000 files, 32 MiB per file, and
128 MiB total. Builds have a timeout and terminate owned child processes on
shutdown. The HTTP server serves only the selected asset directory, validates its
loopback Host header, rejects path traversal/symlink escapes, and uses no-store
responses. Its `/__jx_dev/version` endpoint supports update polling. Successful
builds publish a bounded immutable asset snapshot; partially written or failed
builds cannot replace the served application. The development client is served
at `/__jx_dev/client.js` and is injected only by this server.

Saved CSS changes under `jx.webDirectory` now use a separate resource revision:
they skip Maven, javac and TeaVM and replace local stylesheets after loading the
candidate, without capturing checkpoints or replacing the React root. Relative
CSS imports and CSS resource URLs resolve under versioned snapshot paths. Two
resource snapshots are retained. Missing previously published resources reject
publication and keep the previous snapshot; restore the file to recover. Resource
deletion/rename is deliberately conservative and is not yet general graph-aware
invalidation. Standalone image elements and absolute CSS URLs are not yet covered
by this resource-refresh proof.

Eligible static DOM text changes now use [React-owned text revisions](decisions/0011-development-text-updates.md)
within the existing compiled generation. They preserve mounted components and
focus and skip compilation/bundling. This applies to text directly returned by
functional components; Java expressions, attributes, structural changes, helper
inputs and custom component children still compile. New tabs and reconnects get
the latest text data. See the [separate text benchmark](evidence/development-text-updates.md).

HTML and web bootstrap edits explicitly reload the document. Supported Java/JX
changes now use [persistent compiler and bundler workers](decisions/0010-persistent-development-worker.md)
after the initial Maven build. Unsupported project configurations report their
Maven fallback; results whose input snapshot has changed during compilation are
discarded. `/__jx_dev/events` supplies SSE notifications (at most eight concurrent
streams, periodic reconnection), with one-second polling for recovery. Build logs
include the content revision and coordinator-clock build/publication durations;
browser update events contain separately measured browser durations. These are
partial implementation and timing evidence, not qualification of the complete
[approved fast-development plan](approved-fast-dev-plan.md).

For the Todo application, keep its Spring API running on port 8181 and start the
frontend separately:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -f examples/todo-app/pom.xml \
  dev.jx:jx-maven-plugin:0.1.0-SNAPSHOT:dev \
  -Djx.port=4180 -Djx.apiOrigin=http://127.0.0.1:8181 \
  -Djx.apiSessionCookie=JXSESSION
```

Open http://127.0.0.1:4180/todos for hot updates. The development proxy forwards
only `/api/` to that loopback backend, with bounded bodies and timeouts. It rejects
cross-origin mutations. By default it strips cookies and authorization headers.
The explicit session option forwards only the selected cookie and `X-CSRF-TOKEN`,
never `Authorization` or other cookies. Backend session cookies must be host-only,
`Path=/`, `HttpOnly`, and `SameSite=Lax` or `Strict`; `Secure` is preserved, never
removed. Invalid/duplicate session cookies or external/non-normalized locations
fail before response headers are published. The proxy never follows redirects.
Cookies are scoped by host, not port; the two loopback origins deliberately share
one backend session. This is not isolation between unrelated apps on the same host.
Configure the Todo password hash as described in the [session proof](evidence/session-csrf-todo.md).
The page served directly by the backend on 8181 is the normal packaged app.

`npm run test:hot` copies the Counter and Todo sources into isolated cache
directories, edits `.jx` and CSS, and verifies actual Maven-driven state-preserving
updates in Chrome. It does not edit the examples or use the developer's Todo data.

The dev command rebuilds only the selected Maven project using locally installed
dependencies. When changing another framework module, rebuild/install that module
first or run the reactor build. For production, serve the built target/site assets
with the application's chosen server; the dev server is not a deployment server.
