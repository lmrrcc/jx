# Functional checkpoint ownership at error boundaries and external roots

This regression slice starts from the qualified protocol-4 integration `fce6423`.
Production `b96308d` corrects two reproduced ownership defects and uses protocol
**5** for the changed functional-instance registry. It does not claim additional
React pair coverage or a completed hot-reload task.

Source inspection identifies two distinct risks. `React.boundary` converts its
fallback without a current hot owner frame, so children from different component
owners can receive the same local path. Functional commits are also stored only
by that path and capture does not verify their actual root token. A foreign-root
commit can therefore overwrite another foreign owner; removing that last owner
can conceal the remaining live instance.

The regression consumer uses actual React error boundaries with two same-shape
fallback counters. It checks distinct committed payloads, keyed parent movement,
existing DOM identity, and state restoration into an independent TeaVM generation.
The same assertions run with portals outside the root DOM. A separate case mounts
two exported Java wrappers in independent native roots; their ordinary JX child
instances must block capture while either is mounted, including after the last
committed duplicate path is unmounted and after the JX root is closed. Rejected
capture must leave all remaining controls and DOM nodes usable.

The implementation uses public React context for the boundary's actual
receiving root and an exact bound owner position for fallback conversion. A stable
native hook ref identifies each functional instance independently of its path.
An insertion effect owns registration until actual unmount; a layout effect records
only that instance's committed frame and connection status. Hiding Activity cannot
remove a still-live foreign owner from the registry. Capture verifies exact root
membership before encoding and rejects disconnected owners or duplicate paths.
Fallback conversion scopes never publish hook state or approve speculative class
attempts. No root identity is inferred from DOM position or path spelling. The
native boundary keeps its own React class identity and reads the public context;
the fallback callback does not call hooks.

## Executed RED/GREEN evidence

The unchanged production under source `1a2df5e` passed 126 JVM tests and TeaVM
compilation in 7.893 seconds. All three new Chrome checks then failed: each local
and portal pair produced only one checkpoint at an `external/...` path, while the
foreign-root test received a successful snapshot instead of a rejection.

After the correction, the same selected reactor passed **126 JVM tests** (102 core,
17 React, 7 Elm) and TeaVM in **4.777 seconds**. All three focused browser checks
passed in **2.1 seconds**, including the added external Activity hide/show assertions.
The complete runtime suite then passed **75 checks in 10.9 seconds** (74 Chrome
cases plus the Node registry export contract). Existing class journal, retained
keyed/portal identity, capacity recovery, nullable/Pure and candidate preflight
checks remain green. Active protocol 1, 3 and 4 rejection against the compiled
version-5 candidate is covered without initializing the candidate application.

Logs/artifacts use `/private/tmp/jx-hot-boundary-` with `red-build.log`,
`red-results`, `green-build.log`, `green-results` and `full-runtime-results`.
The Maven cache is private; no snapshot artifact was installed. Conformance and
interaction ledgers/goldens are unchanged. No full conformance, mutation campaign,
push gate, Verify or publication ran for this slice. The actual Maven-source
drift test is updated to version 5 versus 4 but has not been rerun on this slice;
the preceding protocol-4 integration's real-build result remains separate evidence.

The exported wrapper in the fixture has no hooks. General preservation of hooks
declared directly in a frameless exported component remains a separate requirement.
Hidden functional/class preservation remains unqualified: disconnected functional
owners now cause conservative refusal, and existing class guards remain unchanged.
Automatic preflight registry generation and complete incoming-owner coverage remain
open. A fresh development page is required when migrating from protocol 4 to 5.
