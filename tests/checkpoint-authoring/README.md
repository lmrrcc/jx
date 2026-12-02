# Authored checkpoint and generated bootstrap proof

This Java/.jx consumer declares `Counter.stateCheckpoint` and sets
`jx.browserMainClass`. Maven discovers the typed declaration, generates the neutral
TeaVM entry and exports the candidate registry; there is no handwritten registry
or entry wrapper. `Probe` is test-only browser instrumentation for main/static
initialization and constructors.

From the repository root, with the existing npm/Chrome prerequisites:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/checkpoint-authoring -am install
npm run test:hot -- --grep 'generated class registry'
```

The Chrome test copies this module into an owned temporary project, starts the
actual Maven dev goal, edits `.jx`, and waits for genuine javac/TeaVM rebuilds. It
proves preserved state, candidate validation before startup and old-root disposal,
live old handlers after throwing/schema-invalid decode, then corrected recovery
using the latest old value. It also checks that dev output leaves production assets
alone. The fixture runs under actual React Strict Mode.

The source compiler/JVM tests separately cover Pure classes, nullable/Presence
state, mapped diagnostics, source ownership and configuration validation. This
proof does not establish hidden class checkpoints, arbitrary application initializer
isolation, automatic codec generation, or faster compilation.
