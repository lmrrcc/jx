# Authored class checkpoint and generated candidate registry

R-28-04b3a extends the explicit preflight contract with source discovery and a
neutral Maven-generated TeaVM entry, implemented in `12f9671`. It builds on protocol 6 and atomic checkpoint
validation. Publication, combined conformance, mutations and Verify remain pending.

## Contract

A direct `.jx` class can declare one `public static final
ClassComponentType.Checkpoint<State> stateCheckpoint` field. The compiler checks
the exact state type and declaration shape; javac validates the codec and maps
errors to the original `.jx` source. Generated normal/Pure descriptors bind the
declared codec after their nullable-state policy. Existing `ClassSpec` constructor
overloads remain available; its record shape gains one boolean.

With `jx.browserMainClass` configured, the Maven `generate` goal discovers those
opt-ins and writes a neutral `jx.generated.BrowserEntry`. TeaVM must use that entry
as `mainClass`. Its nested exported `JxClassCheckpoints.validate` references the
exact generated descriptors, while its outer main delegates to the application.
It neither loads application classes during the build nor calls application main
from preflight. Ordinary-Java/JAR descriptors can be listed explicitly as typed
static field references; automatic dependency metadata discovery is separate.

Descriptors and codecs must initialize purely. This compiler integration cannot
sandbox arbitrary Java static initializers or codecs, and does not infer ownership
of a dynamic tree. Duplicate references, invalid Java names and over 4,096 entries
fail. The registry retains its exact signature/schema validation and rejects
unknown captured identities before old-root disposal.

The generated entry has one fixed owned source path. A separate manifest protects
handwritten files, unchanged generation preserves timestamps, and disabling the
feature removes only owned source/class files. Classfile SourceFile metadata
protects similarly named handwritten dollar-sign types. No output path from a
configuration value is interpolated into generated Java or followed as a file.

## Executed evidence — 26 November 2026

- Fixture-only `7b53d42` fails both compiler contracts on unchanged production:
  the declaration is silently ignored by `JX`, and malformed declarations receive
  no source diagnostic. Both pass after binding and declaration validation.
- The initial integrated install passes **206 JVM tests** (102 core, 17 React,
  69 compiler, 18 Maven) and the actual consumer TeaVM/browser build in **15.956 s**.
- The actual Maven dev/Chrome scenario passes in **23.5 s**: one valid save retains
  counter 1; throwing and null-decoding candidates preserve the old DOM identity,
  application initializer/main/constructor counts and working handlers; later valid
  code restores counter 3 instead of constructor value 41, then increments to 5.
  The test records the loader's public `jx:hot-error` events and no uncaught errors.
- The first browser attempt incorrectly waited for `pageerror` instead of the
  loader's handled error event and timed out. The harness was corrected without
  changing production behavior. An earlier fixture build used an unsupported
  class descriptor root overload; it was replaced with an ordinary functional
  `.jx` App containing the class before the passing qualification.

The final install passes **209 JVM tests** (102 core, 17 React, 71 compiler,
19 Maven) and TeaVM in **17.294 s**. It includes the additional qualified-name,
shadowing, exact codec-diagnostic, and malformed-manifest preservation tests.
Independent review found an unbounded read of the fixed-size ownership marker;
the generator now checks its exact byte length before reading. Both oversized and
same-size corrupt markers fail before changing source or class output. No further
blocking defect was found in the declared boundary. The later component-JAR ABI
must retain its own metadata qualification: this slice discovers only local source
opt-ins and explicitly listed descriptor fields, not arbitrary dependency metadata.

The complete actual Maven development suite then passes **5/5 checks in 1.4 min**:
generated class registry (21.8 s), compiled attestation discovery, ordinary Counter
source/CSS/error/schema recovery (27.5 s), actual runtime drift/missing export
(23.7 s), and Todo form/focus/URL/MVU state without HTTP replay (10.8 s). This uses
the final installed generator and private runtime artifacts; no checks are skipped.

A subsequent declaration audit reproduced a compiler exception for
`foreign.jx.ClassComponentType.Checkpoint<Model>`: nested-type resolution recursed
past the package boundary. A regression now requires the ordinary authored
`JX111` diagnostic. The one-condition fix stops that recursion and all **71 compiler
tests pass in 34.548 s**. This later malformed-input repair does not change generated
Java for the valid browser consumer; the five-workflow execution above precedes it.
Logs are `jx-checkpoint-qualifier-red.log` and `jx-checkpoint-qualifier-green.log`
under `/private/tmp`.

The dependency-index integration review also confirmed that a later compiler can
return both authored and imported metadata in `Compilation.components`. Automatic
discovery now requires an actual generated source path, even if a dependency index
advertises a checkpoint. The regression supplies such external metadata and proves
it is excluded unless explicitly named. All **four bootstrap tests pass in
3.728 s** (`jx-checkpoint-bootstrap-source-scope.log`). This preserves the declared
source-only discovery boundary and avoids eagerly initializing dependency classes.

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/checkpoint-authoring -am install
npm run test:hot -- --grep 'generated class registry'
```

The qualification worktree is `/private/tmp/jx-class-checkpoint-authoring`, using
its own physical Maven repository and the existing locked node dependencies.
Logs use `/private/tmp/jx-checkpoint-authoring-`; Chrome is the only browser here.
No full React feature-pair or fast-rebuild latency credit is claimed. Hidden class
updates, complete incoming owners, exported hook preservation and general codec
generation remain separate roadmap requirements.
