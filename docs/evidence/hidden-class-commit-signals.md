# Hidden class commit signals

R28-04b investigation, based on the qualified Pure checkpoint slice `151f1b1`.
This is a native React control, not a new checkpoint admission rule. The existing
conservative hidden-update rejection remains in place.

## Question and acceptance criteria

Can a public React boundary identify the committed state of a specific hidden
class, including `shouldComponentUpdate=false` and native Pure bailouts, without
accepting an abandoned derived-state attempt or another descendant's commit?

The fixture observes normal, skipping, and Pure native classes under StrictMode
and Activity. It records class render/commit/mount/unmount, queued callbacks,
public refs/state, an owner insertion effect, a rendered child's insertion/layout/
passive effects, and two `Profiler.onRender` callbacks. Operations are flushed by
actual `React.act`, with a controlled Promise for a suspended derived attempt.
There are no Fiber/private-field reads, custom schedulers, sleeps, forced renders,
or substitute renderer. Public instance-state samples are observations, not
evidence sufficient to promote a checkpoint candidate.

Required observations: hidden own updates and empty-update callbacks; hidden
props derivation; reveal/reconnection; suspended derivation followed by a retained
descendant update and cancellation; deletion while callbacks are pending; fresh
remount. The browser test attaches every observed step as structured JSON.

## Public contract

[Profiler](https://react.dev/reference/react/Profiler) documents `onRender` for
the profiled subtree. Its commit time is shared by profilers in that commit; it
does not identify which class committed. Profiling is disabled in ordinary
production builds. `onCommit` and `onPostCommit` are not documented public
Profiler props and are deliberately not used by this investigation.

[Activity](https://react.dev/reference/react/Activity) documents effect cleanup
while hidden, continued lower-priority rendering, and effect reconnection when
shown. It does not expose a separate hidden-class commit observer.

## Observed boundary

| Operation | Native observation | Checkpoint implication |
| --- | --- | --- |
| Hidden normal/Pure state change | State and hidden DOM update; rendered child's insertion effect runs, owner does not re-render; class commit, layout effect and inner Profiler stay silent | The child can witness this rendered attempt, not every class update |
| Hidden explicit SCU=false state change | State becomes 1 while DOM remains 0; no owner/child insertion, class commit, callback or inner Profiler | No per-owner public witness in these mechanisms |
| Hidden Pure empty patch | No child insertion or render; only outer Profiler fires | Adding an artificial policy or render would change native semantics |
| Hidden props derivation | Owner insertion fires; state becomes 2, skipped class DOM can remain 0 | This props attempt does not prove a preceding own update by itself |
| Suspended derived-state attempt | Public instance state reads 99; original DOM stays 2 | A public instance read is not a committed snapshot |
| Urgent retained-descendant update | DOM becomes `2:1`; both Profilers fire and sample 99, with no class commit or owner insertion | Subtree commits plus live instance reads demonstrably promote uncommitted state |
| Cancel/release abandoned attempt | No 99 class commit or DOM appears; a later Activity change restores the public instance's state sample to 2 | State sampling can remain speculative even after a cancellation |
| Delete while hidden | Owner insertion cleanup runs, DOM is removed, pending callback never fires; remount creates a new peer and state | Disposal must retire the owner rather than save its last observed mutable instance |

Reveal reattaches the same public class ref and DOM with state 2. In the pinned
native runtime, normal classes deliver both queued callbacks on reveal; Pure
delivers the changed-state callback but not the empty-patch callback; the explicit
SCU=false control delivers neither. The tests record this native behavior rather
than assuming all delayed callbacks are eventually delivered. Reconnection can
provide a fresh own mount witness; it does not supply a checkpoint while hidden.

This disproves the proposed general use of ancestor Profiler callbacks or live
class state sampling. It does not prove that no future public API could support
the requirement. Hidden own-update checkpoint support remains open, with the
existing conservative rejection unchanged. A rendered-child insertion witness
alone would leave skipped and no-output cases uncovered and is not adopted as a
complete solution. The next independent vertical is typed candidate decoder
validation before old-root teardown (R-28-04b3).

## Execution

On 26 November 2026, `./mvnw -B -ntp
-Dmaven.repo.local=.cache/maven-repository -pl tests/runtime-browser -am package`
passed the existing 110 JVM checks and actual TeaVM compilation in 5.186 s.
`npm run build:runtime` passed. The focused native Chrome suite passed **3/3** in
1.4 s on port 59192. The initial exploratory assertions assumed all callbacks
would be delivered on reveal and failed for SCU/Pure; those expectations were
replaced with the actual native observations above. This was not a JX production
regression/fix and no production checkpoint behavior changed.

Source is `HiddenClassCommitProbe.java` and `hidden-class-commit.spec.js`.
Each case writes and attaches `native-public-commit-signals.json`, including all
attempt, callback, lifecycle and sampled-state observations. Local build log:
`/private/tmp/jx-hidden-class-commit-build.log`; final browser artifacts:
`/private/tmp/jx-hidden-class-commit-final-results`. No full conformance run,
mutation campaign, integration gate or Verify was run for this investigation.
No compatibility credit or hidden checkpoint support is claimed.
