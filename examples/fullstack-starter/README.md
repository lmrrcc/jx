# React and Spring in Java

This is the canonical JX Maven template. Its home preserves the classic Vite +
React v7.2.2 example. The visible edit instruction deliberately reads
`src/App.jx` rather than the template's `src/App.jsx`, because the application is
authored in JX; the file is `web/src/main/jx/org/example/starter/web/App.jx`.

The separate `/api-demo` page sends a public greeting to Spring. `contract` defines
the records and annotated operation; `web` receives a generated cancellable
client and `server` receives a generated strict MVC adapter. HTTP paths and JSON
field names are authored only in the contract. A schema mismatch returns 409
before the operation runs. No request is automatically retried, and cancellation
cannot undo work that already reached the server.

Use JDK 25, Node.js 22 or later and npm. Unix and Windows Maven wrappers are
included, with a pinned distribution checksum. The framework candidate artifacts
must be available in your configured Maven repository; public artifact publication
is a separate release gate.

To develop with the installed candidate:

```sh
./mvnw jx:dev
```

Open http://127.0.0.1:4173 or http://127.0.0.1:4173/api-demo. The root command
builds the reactor, starts the frontend worker and Spring, and stops all owned
processes on Ctrl+C. `-Djx.port=4180` selects another browser port. UI edits use
the persistent frontend without restarting Spring. Server edits rebuild and
restart only Spring; contract edits stage both generated halves before switching.
Compilation errors retain the previous working application. A failed Spring
startup restores the previous JAR. POM, lockfile or wrapper changes require a
session restart. Development currently supports the root servlet context.

To build a standalone application:

```sh
./mvnw package
java -jar server/target/jx-starter-server-1.0.0-SNAPSHOT.jar
```

Open http://127.0.0.1:8080 for the counter or
http://127.0.0.1:8080/api-demo for the API example. The packaged JAR serves both UI
and API and needs only Java at runtime. On Windows use `mvnw.cmd`.
The root build checks Java/Node/npm and installs the exact npm lockfile when the
toolchain or dependency inputs change. Generation itself runs no commands.

The server listens on loopback by default. This greeting stores no user data and
does not demonstrate authentication. Production hosting, access control and
deployment configuration belong to the application.

The generated project imports the JX BOM and uses the optional Spring starter.
Its development proxy is enabled only by the coordinator; ordinary JAR startup
uses Spring's packaged resources. The generator performs no installation or execution.
Upstream template assets are MIT licensed; see `VITE-LICENSE.txt`.
