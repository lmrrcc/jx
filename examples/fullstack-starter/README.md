# React and Spring in Java

This is the canonical JX Maven template. Its home preserves the classic Vite +
React v7.2.2 example. The original visible `src/App.jsx` text is intentional;
edit `web/src/main/jx/org/example/starter/web/App.jx`.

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

To build with the installed candidate:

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

The framework's one-command development coordinator is tracked separately from
this initial template. The generator itself performs no installation or execution.
Upstream template assets are MIT licensed; see `VITE-LICENSE.txt`.
