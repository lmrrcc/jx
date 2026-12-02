# Native field insertion at an injected fragment boundary

R-28-02b follow-up on the class editor qualification (`b3d13f5`), tested against
IntelliJ `IU-261.25134.95`, Java 25, on macOS ARM64. This change does not establish
complete Java IDE parity. The injected Java gutter limitation was still open in
this run; the later [method gutter follow-up](native-java-gutters.md) qualifies
that separate, bounded capability.

## Reproduction

The real Java completion list exposes both the record field `count` and its
accessor `count()`. Both are accessible from the enclosing Java class. The first
class qualification selected the accessor; it did not qualify field insertion.

`JxFieldCompletionTest` selects the actual `PsiField` after both `state().` and
`state().co` in the shared class consumer's markup expression. Unchanged
production fails these two cases with:

```text
IllegalArgumentException: Invalid range specified: (1664, 1662)
DocumentWindowImpl.doPrepareReplaceString
DocumentWindowImpl.prepareReplaceString
DocumentWindowImpl.replaceString
VariableLookupItem.handleInsert
```

The native `.java` controls, incomplete-file-end case and public injection-mapping
check pass: **2 failed, 4 passed**. This isolates the failure to an intermediate
injected fragment boundary, rather than to the field's Java accessibility.

## Correction

The native field handler replaces the name already inserted by completion.
The pinned document window reduces this to a no-op at the end of a copied
fragment. Its next fragment's synthetic prefix advances the replacement start
past its end. JX now assigns each intervening synthetic gap to the preceding
fragment's suffix instead. The initial prefix stays on the first fragment.

The compiler output, host ranges and cancellation checks are unchanged. The
implementation uses the existing public `MultiHostRegistrar.addPlace` contract:
there is no custom insert handler, filtered field candidate, private SDK access
or exception suppression. The primary native handler is
[VariableLookupItem](https://github.com/JetBrains/intellij-community/blob/master/java/java-impl/src/com/intellij/codeInsight/lookup/VariableLookupItem.java);
the relevant document-window loop was also inspected in the installed SDK.

## Evidence

The exact six tests pass after the single injector change. The completion tests
compare the entire authored source, resolve the result to the real `PsiField`
and execute native Undo/Redo. The unfinished EOF case does not materialize
synthetic closing code. The public `DocumentWindow` check verifies the complete
Java projection, every copied range, non-editable generated characters, absence
of empty editable fragments and a selection spanning a synthetic gap. It does
not claim that every arbitrary document replacement across markup is supported
or that the SDK itself rejects all such replacements.

| Check | Result |
| --- | --- |
| Unchanged production, six regression/control checks | 2 failed, 4 passed |
| Same checks after the fix | 6 passed in 16 seconds |
| Complete IntelliJ SDK suite | 111 passed, zero failures/errors/skips |
| ZIP and Plugin Verifier 1.411 | Built; compatible with IU-261.25134.95 (15 deprecated, 18 experimental API usages) |
| Package byte identity | Current compiler/server JARs match the installed ZIP contents |

The complete Gradle command finished successfully in 1 minute 55 seconds,
including the existing native completion, imports, inspections, rename and
formatting regressions. The ZIP SHA-256 is
`301f75981e021dabbb611c35b424ddfdd1668f056a72ed1e02bd790668d8bf35`.

Run from `tooling/intellij`:

```sh
./gradlew --no-daemon '-PideaLocalPath=/Applications/IntelliJ IDEA.app' \
  test --tests jx.intellij.JxFieldCompletionTest --tests jx.intellij.JxInjectionMappingTest
./gradlew --no-daemon '-PideaLocalPath=/Applications/IntelliJ IDEA.app' \
  test buildPlugin verifyPlugin
```

From the repository root, run
`java tooling/vscode/VerifyPackages.java --intellij-only` for package byte identity.

This SDK-only change reuses the same core classes/compiler/server JARs qualified
by the parent slice. No framework runtime, compiler transformation or VS Code
behavior changes. Full publication gate and Verify remain separate requirements.
