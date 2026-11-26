# Functional checkpoint ownership at error boundaries and external roots

This regression slice starts from the qualified protocol-4 integration `fce6423`.
The new source is unexecuted until the coordinated mutation window releases.
It does not claim additional React pair coverage or a completed hot-reload task.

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

The proposed implementation uses public React context for the boundary's actual
receiving root and an exact bound owner position for fallback conversion. A stable
native hook ref identifies each functional instance independently of its path;
capture must validate root membership and reject duplicate checkpoint paths.
Conversion scopes must never publish hook state or approve speculative class
attempts. No root identity is inferred from DOM position or path spelling.

The exported wrapper in the fixture has no hooks. General preservation of hooks
declared directly in a frameless exported component remains a separate requirement.
Production changes and RED/GREEN evidence are pending.
