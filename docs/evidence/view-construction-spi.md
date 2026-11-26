# Core View construction notifications

This is the core boundary for renderer-owned construction provenance. It does not
establish React owner-stack parity or hot-reload subtree rebinding.

`jx.spi.ViewConstructionRuntime` receives `created(View)` and
`copied(View copy, View original, boolean refReplaced)`. Core record constructors
validate and assign every field before the first notification. Copy factories
notify creation first, then provide the exact supplied original description.
Nested `View.Keyed` descriptions still flatten their stored element, while their
copy notification retains the supplied original's identity.

The ref flag records explicit native ref replacement, even when the explicit
class-ref argument is null or identical to the original. Overloads retaining the
old ref pass false. DOM copies use the presence of a `ref` attribute; functional
refs inside typed Java props remain opaque to this boundary. No notification
invokes a component or ref callback.

Discovery uses the class loader that owns the core SPI, never the first caller's
context class loader. At most 16 registered providers are examined. Zero
supported providers leaves ordinary core behavior unchanged; ambiguous,
recursive or failed discovery remains an explicit cached failure. Notifications
run synchronously outside the discovery lock, with a per-thread recursion guard
cleared in `finally`. Providers own any renderer metadata and concurrency policy;
core retains no notified views and does not infer a mounted owner from a thread.

Framework `View.Extension` implementations can call `ViewConstruction.created`
after establishing their own final fields and invariants. Provider constructors,
support checks and notifications must not construct views recursively, invoke
components, attach refs, block or perform external effects. Callback errors
propagate unchanged.

## Evidence

On 2026-11-26, this command passed all 92 core tests:

```sh
./mvnw -B -ntp -Dmaven.repo.local=/Users/luca/Workspace/jx/.cache/maven-repository \
  -pl jx-core test -l /private/tmp/jx-view-construction-core-test.log
```

Six new tests use separate core class loaders and temporary, test-only service
registrations. The compiling provider/consumer fixtures exercise fully assigned
records, validation before notification, defensive child copies, exact original
identity and ref intent, absence/inactive providers, duplicate/bounded discovery,
recursive discovery/callback rejection, original exception/error identity and
guard recovery, and concurrent callbacks outside the discovery lock. The runner
does not change its context class loader; providers must resolve through the
loader that owns each isolated copy of core. No test provider is packaged in
production resources. `git diff --check` also passed.

An initial narrow test run exposed an assertion-order mistake in the test fixture
(checking the last copy event after constructing another extension). The assertion
was moved immediately after the copy; no production behavior was changed to make
that assertion pass.

## Remaining qualification

The subsequent [React construction implementation](forwarded-view-creation.md)
now exercises TeaVM service discovery and platform selection through actual
browser/Node consumers. That evidence records its 198 JVM, 1,081 conformance and
34 runtime passes separately from this original core-only check. The ordinary
construction path still bypasses hot reload. Compatible hot subtree rebinding,
complete native provenance and remaining class checkpoint limits are separate
obligations; no mutation or publication-gate result is claimed for this SPI.
