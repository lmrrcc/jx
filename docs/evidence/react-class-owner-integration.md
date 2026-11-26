# Class authoring, ownership and checkpoint integration

26 November 2026. Tested source **`5b2b024`** combines the preceding
[React option integration](react-options-integration.md) with legacy and sparse
class authoring, live default metadata, absent element configuration, shallow
native element materialization, retained portal identity and exact skipped-class
owner attempts. This is local qualification; focused PR gates and Verify remain
separate requirements.

## Executed checks

The selected Maven reactor `-pl tests/conformance,tests/runtime-browser -am package`
passes **192 JVM tests**: 86 core, 17 React, 7 Elm, 67 compiler and 15 Maven plugin.
Actual TeaVM browser, runtime and server applications compile. The build completes
in 38.270 seconds; log: `/private/tmp/jx-react-class-owner-build.log`.

`BENCH_UPDATE=1 BENCH_PORT=59190 npm run test:bench` exits 0. Its 15 reporter tests,
browser/server/lazy/production builds and **1,081 conformance checks** pass, with
223 declared not-applicable cells across 163 cases:

| Mode | React | JX |
| --- | --- | --- |
| Client, including Node-only checks | 161/161 | 160/160 |
| Hydration | 121/121 | 121/121 |
| Exact static HTML | 127/127 | 127/127 |
| Lazy route | 132/132 | 132/132 |

The reviewed golden diff adds exactly five all-pass rows: `class-legacy-authoring`,
`class-sparse-authoring`, `class-live-defaults`, `class-null-config` and
`memoized-portal`. No previous result changes. The interaction ledger is unchanged:
**64/6,328** registered pairs have complete declared-mode witnesses; 6,264 remain
without complete evidence. Co-occurrence does not earn new pair credit.

The independently built runtime suite passes **34/34 Chrome checks** in 15.7
seconds. This includes connected props-only skipped class commits with defaults
and refs, rejection of unmatched speculative attempts, independent-generation
state restoration, foreign-root rejection and logical ownership through portals.

## Integration decisions

Native class construction now receives the shallow materializer while retaining
the live-default binding's single-host lifetime and failure eviction. The exact
attempt token passes unchanged through class props copies and the existing native
owner wrapper. Class rendering still delegates to React. Documentation conflicts
retain both the compiler evidence and the later scoped mutation outcomes.

## Qualification boundaries

The preceding sixteen scoped mutant kills qualify production `cc929bb`. Native
materialization moves seven mutation anchors, so those historical results do not
automatically qualify this source. The owner-depth, portal-retention, new compiler,
live-default and journal mutations remain separately scheduled.

This candidate does not include the ServerFunction/generated-reference branches,
the subsequent nullable-checkpoint work or the forwarded-creator correction.
Outside-render/forwarded creation ownership and authored diagnostic locations,
complete hidden/Pure/incoming checkpoint behavior, cross-browser and installed
IDE qualification remain open. No G0, starter, latency or new compiler-service
hot-reload completion is claimed.
