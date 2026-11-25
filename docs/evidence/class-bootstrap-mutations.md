# Class and server-bootstrap mutation evidence — 25 November 2026

This is a scoped integration campaign, not a new full-catalog score. Candidate
`f49b48f` records the complete bench results; its capability source is `193181f`.
The source combines class slices R-28-03e/f/g from `36aa9dd` with the frozen
preload/sink/act/bootstrap source from `454eb65`. It excludes the subsequent
resume-nonce and resource-header work.

The integrated package passed 56 core, 4 React, 54 compiler, 15 Maven-plugin and
10 language-server tests. The complete eight-project bench passed **931 checks,
181 skipped, across 139 cases**: client 137 reference / 136 JX, hydrate 104,
static 110 and lazy 115 per side. All 54 registered pair witnesses pass; this
does not increase the 54 / 6,328 active pair coverage.

The scratch copy's independent unmutated baseline passed before mutation.
Every mutation compiled and was detected by the relevant observable case:

| Mutant | Detected by | Slice |
| --- | --- | --- |
| `class-pure-policy-suppressed` | `class-pure-policy` | R-28-03g |
| `class-null-patch-callback-lost` | `class-null-patch` | R-28-03f |
| `class-next-context-current` | `class-next-context`, `class-pure-policy` | R-28-03e |
| `class-authored-context-policy-lost` | `class-next-context`, `class-pure-policy` | R-28-03e |
| `bootstrap-string-nonce-object` | `server-bootstrap` | Server bootstrap |
| `bootstrap-style-nonce-dropped` | `server-bootstrap` | Server bootstrap |
| `bootstrap-inline-content-dropped` | `server-bootstrap` | Server bootstrap |

Result: **7 killed, 0 survived, 0 unusable**. Each slice owns only its listed
quota. The catalog contains 139 registered mutants; the historical complete
campaign remains 100. No historical full-results TSV was overwritten.

Run exclusively, without other local builds or browser suites:

```sh
java tools/MutateBench.java --only class-pure-policy-suppressed,class-null-patch-callback-lost,class-next-context-current,class-authored-context-policy-lost,bootstrap-string-nonce-object,bootstrap-style-nonce-dropped,bootstrap-inline-content-dropped --keep
```

The retained scratch directory is `jx-mutation-2296619748002841958`. Local logs
are `/private/tmp/jx-class-bootstrap-package.log`,
`/private/tmp/jx-class-bootstrap-bench.log` and
`/private/tmp/jx-class-bootstrap-mutations.log`. The read-only verifier
`/private/tmp/VerifyClassBootstrapSources.java` confirmed 27 class capability
files byte-identical to `36aa9dd` and 23 parent capability files byte-identical
to `454eb65`; aggregate registrations were merged and validated separately.

This campaign does not replace each publication branch's integration checks,
push gate, Verify checks or native editor and cross-browser qualification.
