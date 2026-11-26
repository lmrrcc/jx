# Java and JAR reference manifests

Status: implemented locally for R-30-04c1 at `304af18`; focused qualification
passed on 26 November 2026. Integration, mutation, gate and Verify are pending.
The typed-companion follow-up R-30-04c2a is locally qualified at `4e4bd92`, with
its separate [execution record](../evidence/reference-java-factories.md).
Shared client props and generated browser/SSR bootstrap are locally qualified at
`782af21`; see [the client-props record](../evidence/client-reference-props.md).

The Flight and Server Functions proofs used manually repeated module IDs, export
names and codec versions. A reusable JAR needs to publish those declarations
without shipping source files or running application static initializers during
the build. A request must never choose a module path or an arbitrary export.

## Decision

Use explicit CLASS-retained `@ServerReference` annotations on public static final
`ServerFunction.Contract<I,O>` and `ServerFormAction.Contract<S>` fields, and
`@ClientReference` on public component classes with a typed `JX` field. Annotation
values and contract/codecs use shared Java constants. The class-file scanner
checks the actual field descriptor and concrete generic signature, not a
class-name string supplied by a descriptor. It does not load classes.

The client-props extension additionally admits field-level `@ClientReference` on
a typed public static final `ClientPropsContract<P>` in the shared JAR. Its
`CLIENT_PROPS` metadata is distinct from legacy component-only CLIENT metadata;
old readers reject an unknown kind. Generated factories use the actual shared
codec rather than deriving a serializer from arbitrary Java fields.

The original local slice ran `references` at `process-classes`; the typed-companion
follow-up moves it to `compile` after default javac, before downstream consumer
source generation. This ordering is verified by the reactor package; a separate
clean compile-only plugin bootstrap is not claimed. A producer writes a
canonical, versioned, bounded index to `META-INF/jx/references-v1.tsv`, which the
ordinary JAR goal packages. A consumer verifies each imported index against the
declaring class bytes, including all declarations on each indexed owner. It
rejects stale hashes, missing classes, forged metadata, duplicate IDs/exports,
unknown versions and unsupported signatures.

Compiled-entry client bootstraps require a second configured registry execution
at `prepare-package`, after TeaVM, in addition to the early producer index.
Browser/SSR entry paths are owned build inputs whose bytes/hashes are verified
before bundling. The generated bootstrap invokes the native Java
`clientReferences()` entry and checks its exact ID set and original export
metadata; the Counter proof has no hand-authored JavaScript props codec/bootstrap.

The consumer explicitly maps logical module names to project-owned browser,
normal-React SSR or server bridge files. The generator emits the public manifest,
literal webpack module registries and ESM export wrappers. No request is allowed
to select an import or use React's module/export fallback. These generated
artifacts replace the hardcoded Java registries in the real notes and postback
proofs; the native React reference remains independently authored.

Version-one bridge paths use portable ASCII letters, digits, underscore, dot,
hyphen and slash, with no absolute path, empty segment or `.`/`..` segment. This
avoids different URL/webpack interpretations of percent escapes and fragments.

Server wrappers verify the actual exported native function against a
generation-owned, weakly keyed `ReactServerFunctions.ExportMetadata` value before
exporting it. ID, kind and input/output codec schemas must all agree. This check
does not confer authority: the host still checks the exact allowlist, build,
schema, session, Origin, CSRF and bounds, and the Java handler obtains verified
request context before decoding input or invoking application logic.

The bridge module exports its handler namespace as `runtime` and its metadata
reader separately as `describe`. Introspection does not reserve a handler name.
Generated local variables and export aliases avoid collisions with names such as
`runtime`, `checked`, `describe`, `eval` and `arguments`.

## Ownership and compatibility

- The public manifest contains logical IDs, schemas, Java declaration signatures
  and producer provenance. It imports no server code and contains no absolute
  build paths. A private input ledger stays in the consumer target directory.
- Manifest and input-ledger hashes bind the generated configuration to its build
  inputs. They detect accidental/tampered build artifacts; they are not signing
  keys, authorization credentials or a rolling deployment protocol.
- Index version 1 supports concrete function/form/shared-client-props contracts and
  functional component descriptors. Raw types, wildcards, type variables, implicit exports
  and arbitrary reflection are outside this contract.
- Client `propsSchema` is a declared version of the explicit props binding. This
  slice does not derive a general Flight value codec or prove arbitrary props
  serialization from a Java type signature.
- The browser imports only public metadata and its client bridges. Server
  references are native Flight functions; the wire carries no opaque Java peer.
- Export metadata belongs to the original native export in its TeaVM generation.
  A different function, including a bound copy, is not attested by that original
  registration. Native React may still create and use its own bound references.
- Consumer generation verifies indexed owner classes in an exploded directory.
  Build-time freshness additionally attests a bounded, deterministic digest of
  every `.class` relative path and its bytes, so adding an unindexed class also
  requires Maven regeneration. Resources and the generated index are excluded
  from that directory digest. A JAR input uses its whole archive hash. This is
  not an incremental compiler cache and does not follow class symlinks.

## Limits and next slice

R-30-04c2a generates and exercises typed native function/form factories from
producer JARs. R-30-04c2b1 adds shared data-props codecs and generated client
proxies/bootstrap. The [04c2b2 native-slot slice](../evidence/native-client-props.md)
adds shared schema-owned child/function/form slots. It separates bounded data
strings from native references and leaves opaque child resolution to React at
its rendered position. General native-value codecs and broader transport
compatibility remain open. Application handlers and request-context injection remain
explicit Java; small framework adapters still expose their runtime functions.
Generated metadata is not a substitute for Spring authentication, authorization,
tenant isolation, file policy, production streaming, deployment compatibility or
G0 qualification. R-30 and R-31 remain open.

See [the qualification record](../evidence/reference-manifests.md) for checks
actually executed and pending evidence.
