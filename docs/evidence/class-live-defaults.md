# Live class defaults

R-28-03h6, 26 November 2026. Source `ee25548` passes the selected JVM reactor and
eight differential browser projects. Full comparison, targeted mutation and publication
qualification remain pending. The preceding immutable-default contract is
[recorded separately](class-default-props.md).

## Contract

`ClassComponentType.setDefaultProps(ClassProps<P>)` updates the existing class
identity. Null removes the defaults; a value must belong to the exact props
schema. It is type-wide configuration on the renderer thread, outside render or
pure updates. It neither creates a class peer nor schedules a render. Other
descriptor modifiers copy the current defaults into a new, independently mutable
identity; callers must continue to declare descriptors once.

The renderer binds a single descriptor-lifetime `DefaultsHost<P>` when it creates
the native constructor. The host receives the current value at binding and later
assignments before Java publishes a new snapshot. It retains the native type, not
mounted peers. A failed initial binding is evicted from the native constructor
cache, so retry cannot silently bypass the failed binding. There is no listener
list, global descriptor registry or cross-generation state transfer.

Native assignment updates only the owned public `defaultProps` data property,
preserving its descriptor flags. Locked data properties and foreign accessors
are rejected before mutation or foreign setter invocation. Required property
validation is unchanged. Removing defaults can therefore expose an invalid
required input on the next render, just as absent unresolved input can already do.

React owns resolution timing. Changing defaults does not rewrite an element whose
props were already resolved. An explicit null property is a value, whereas an
undefined clone override can remain unresolved until class rendering. The planned
tests compare ordinary state updates and forceUpdate against the actual pin.
Retained unresolved inputs observe replacement defaults on the next render;
already resolved inputs retain their earlier value. Both normal and Pure classes
preserve their state and native identity through replacement, removal and retry.

React's [class defaultProps contract](https://react.dev/reference/react/Component#static-defaultprops)
documents default resolution for omitted and undefined properties. The existing
native class property, not a shadow Java merge, remains the resolution owner.

## Executed qualification

- Four JVM contracts cover schema rejection before host work, binding failure and
  retry, callback failure identity, publication order and snapshot-copy independence.
- A compiling Java consumer renders normal and Pure classes with fresh unresolved,
  retained unresolved and retained resolved element inputs. The shared browser
  assertions exercise no-update assignment, native setState/forceUpdate, removal,
  explicit null, DOM/state retention and failed locked-property assignment.
- `class-live-defaults-host-dropped` removes the live native notification. It must
  compile and be detected only after an unmodified passing browser baseline.

The four focused core tests pass. The combined selected reactor
`-pl tests/conformance,tests/runtime-browser -am package` passes **192 JVM tests**:
86 core, 17 React, 7 Elm, 67 compiler and 15 Maven plugin, in 29.967 seconds.
Browser, server and lazy bundles build successfully. The shared focused command
`BENCH_PORT=59190 node_modules/.bin/playwright test -c tests/conformance/playwright.config.js
-g 'class-live-defaults:|class-null-config:' --workers=1` passes **16/16 checks**
in 25.7 seconds: eight projects per case, including exact initial static HTML.
There is no full conformance-table or interaction-pair update from this partial
run. Logs: `/private/tmp/jx-class-live-defaults-core.log` and
`/private/tmp/jx-class-live-defaults-build.log`. Targeted mutation and native IDE
qualification have not run.

The caller-facing Java API is additive. Ordinary writable `.jx` static field
assignment, arbitrary native accessor/proxy metaprogramming, general class
authoring, editor support and complete hot checkpoints are not implemented by
this slice. None is silently marked complete or accepted as a parity reduction.
