# Public root option availability in the pinned React distribution

Status: all six Chrome probes passed on 26 November 2026 in 2.4 seconds,
on source `de572b6`, with React and React DOM 19.3.1. Development, production
and the packaged public profiling entry each passed both root operations;
there were no skips, unexpected failures or retries.
This is a version-availability investigation, not an accepted parity exclusion
or a completed R-31 capability.

The installed React DOM 19.3.1 source audit found no public `createRoot` or
`hydrateRoot` read of `onDefaultTransitionIndicator`. An internal parameter with
that name does not establish a callable public option. The official
[createRoot](https://react.dev/reference/react-dom/client/createRoot) and
[hydrateRoot](https://react.dev/reference/react-dom/client/hydrateRoot) option
lists, checked on 26 November 2026, do not document it.

The independent fixture in `tests/conformance/root-options/` bundles only public
React entry points. It runs development and production `react-dom/client`, plus
production `react-dom/profiling` if that public export is actually packaged. It
passes a real options object through a Proxy, records property reads, mounts and
hydrates a real Chrome DOM, performs a transition update, triggers a boundary
error, and unmounts. `identifierPrefix` affects a real `useId`, `onCaughtError`
receives the actual child error, hydration retains the original input node, and
layout cleanup is observed. These controls prevent an unexecuted root or broken
options object from masquerading as an unavailable option.

The negative browser observation is limited to these exercised roots and their
synchronous transition/error lifecycle. Asynchronous or suspending transition
paths require separate evidence. The source audit supplies additional context
for this pin; another React release must be investigated independently.

In all six observations, the supplied `onDefaultTransitionIndicator` property
was neither read nor called. The committed prefix, caught-error and cleanup
controls passed; hydration additionally retained the original input node and
read `formState`. These are observations of the exercised public paths, not
permission to silently remove an outstanding roadmap requirement.

The profile is pinned explicitly to 19.3.1 and must be reviewed on a React version
change. Missing public profiling exports are reported as unavailable evidence;
build failures are not skipped. Each test attaches the actual package versions,
public entry point, bundle inputs, option reads and lifecycle observations.

Run from the repository root with installed npm dependencies and Google Chrome:

```sh
node_modules/.bin/playwright test -c tests/conformance/root-options/playwright.config.js
```

The fixture bundles in memory and opens a real browser document, so it needs no
server port or Maven build. It is separate from the conformance result tables and
does not add pair credit. No local gate or CI integration is claimed yet.
The local JSON report, including the per-test observation attachments, is
`tests/conformance/root-options/test-results/root-options-availability.json`.

`formState` is a genuine documented hydration option and its property read is a
positive control here. That read does not qualify Server Functions, permalink,
postback markers or submitted-state restoration; those require their own complete
protocol proof. This investigation neither removes that requirement nor adds an
inert JX callback adapter for a public option the pinned runtime does not use.
