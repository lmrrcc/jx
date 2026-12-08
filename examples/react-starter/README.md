# React starter in JX

The classic [Vite React template at v7.2.2](https://github.com/vitejs/vite/tree/v7.2.2/packages/create-vite/template-react),
with its application behavior authored in Java/JX. CSS and SVG assets are copied
unchanged from that tag. The visible edit instruction deliberately reads
`src/App.jx` rather than the template's `src/App.jsx`, because the application is
authored in JX; the file is `src/main/jx/jx/example/starter/App.jx`.

From the repository root, after installing the framework and npm dependencies:

```sh
./mvnw -Dmaven.repo.local=.cache/maven-repository -f examples/react-starter/pom.xml dev.jx:jx-maven-plugin:0.1.0-SNAPSHOT:dev -Djx.port=4173
```

Open http://127.0.0.1:4173. Click the counter, then change the static heading text
in `App.jx`: React updates it without compilation or remounting. The counter and
focus stay intact. Java expressions, attributes and structural edits still compile.
See the [text measurements](../../docs/evidence/development-text-updates.md) for scope and latency.
CSS saves in `src/main/web/App.css`
update without recompiling Java or remounting React. After the initial Maven build,
Java/JX saves use persistent compiler and bundler workers. Add `-Djx.devMode=fast`
to require that path (fail instead of falling back), or `-Djx.devMode=maven` to
compare the full lifecycle. This is a local browser example, not the full-stack project generator.

Upstream template assets are MIT licensed; see `VITE-LICENSE.txt`.
