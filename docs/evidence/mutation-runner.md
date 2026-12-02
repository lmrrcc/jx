# Mutation runner failure classification

2 December 2026. Local implementation; full gate and Verify pending.

The runner previously counted any nonzero browser-suite result as a killed
mutation, including its own six-minute timeout. Its timeout handler also replaced
the child log. A regression using the former classification reproduced false
credit for a timed-out process, even when a partial assertion report existed.

The runner now distinguishes successful, failed, timed-out and aborted process
completion. Only an ordinary failing exit with named JX cases and a completed
failure summary can receive detection credit. Browser launch/context failures,
worker startup failure, interrupted suites, missing reports and outer process
timeouts are unusable results; they make the campaign fail. A passing mutated
suite still means the mutation survived. Compilation failures remain invalid.

Timeouts preserve the process output and append the reason. Owned processes are
terminated on timeout or cancellation, and standard input is closed for these
noninteractive commands. These guards do not prove that every assertion failure
is caused by the mutation; a passing unmutated baseline and examination of the
reported behavior remain necessary.

`java tools/MutateBench.java --check` checks the classification and exercises real
Java child processes that pass, report an assertion, exit abnormally or exceed
their timeout. The timeout check also verifies preservation of the child output.
The check is included in the matching 26-step local push gate and Verify workflow.
It does not run a browser mutation campaign or update historical mutation credit.

The separate campaign uses the integrated runtime/compiler source at `969cb75`
(accepted unchanged in merge `8b67e09`) and tool blob
`796825c41f706190a027cac9ccd222f933456947`. Its unmutated four-mode JX baseline
passed. `owner-stack-conversion-depth` was detected by
`functional-owner-call-sites` and `runtime-utilities`. The first
`owner-source-site-dropped` attempt exceeded the existing process deadline during
host contention and was correctly reported as **unusable**, with the child log
retained. That failed campaign receives no complete-campaign credit.

After host load dropped, a fresh isolated baseline and the unchanged source-site
probe completed: **one killed, zero survived, zero unusable**. The actual failures
were missing original tag locations in client, hydration and lazy modes; the
expected first tag is `FunctionalOwnerCallSites.jx` line 17, column 17. These are
two selected mutation witnesses, not a refreshed result for the full registry.
The consolidated conformance result and all historical mutation rows remain
unchanged. Restoring the original source, rebuilding with JDK 25 and Node 26,
and rerunning all JX modes produced 573 passes and three client failures after
Chrome closed its contexts with macOS display-link errors. That aggregate is
not recorded as passing. The unchanged owner-source controls and those three
affected cases were then repeated across their applicable modes: 17 passed and
three declared mode exclusions. The complete push gate and CI remain required
for the tool fix.

Run a selected campaign separately, without concurrent builds or browser suites:

```sh
java tools/MutateBench.java --only owner-source-site-dropped,owner-stack-conversion-depth --keep
```

Full R-31 acceptance still requires current mutation evidence and the remaining
API, interaction and option-level qualification.
