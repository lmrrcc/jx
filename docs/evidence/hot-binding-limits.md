# Hot binding capacity and root lifetime

This fixture-only qualification runs against the completed-slot publication and
protocol-3 runtime at `8fcb8a5`. The application uses public Java `View`, hooks,
error boundaries, root callbacks, and `React.Root.close()`. It does not modify
production code or use React Fiber internals.

## Failed construction and retry

One static retained component View first mounts outside an error boundary and
its counter is incremented to two. A descendant inside the boundary then tries
to return an immutable static collection containing 4097 references to that
same View. The per-View/root limit rejects the construction before those
children render or commit. The boundary and root caught-error callback both
receive the explicit capacity error.

The test repeats the failure, checking that the warm counter keeps its actual
DOM node, state and render bailout during parent updates. It remains
interactive and advances to three. A new boundary key then retries with two
children under a different structural path. This matters: a cache filled by
incomplete slots cannot hide its capacity leak by reusing the first two old
positions. The retry succeeds, starts two independent counters at zero, and
an update to one leaves the other and the warm counter unchanged.

This proves rejection and recovery without mounting thousands of valid child
instances. It does not measure performance or prove that all 4096 permitted
positions can be mounted. The existing warm position also belongs to the same
per-View/root capacity.

## Closing and remounting

The second check closes the public root, verifies removal of the old DOM and
root registration, and observes the test protocol's closed token and cleared
binding map. It mounts the same Java component and static retained View in the
same TeaVM module and DOM container. The new root receives a different token,
new DOM and initial state zero. Calling `close()` again on the old public root
does not remove the replacement root. The replacement remains interactive and
its retained child skips a parent update.

Token/map observations use the existing development protocol; state and DOM
identity assertions are independent observable checks. This is a same-module
root-lifetime test, not an independent-generation state restore.

## Executed checks

On 2026-11-26:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl tests/runtime-browser -am package \
  -l /private/tmp/jx-hot-binding-limits-build-final.log
npm run build:runtime
env RUNTIME_PORT=59194 node_modules/.bin/playwright test \
  -c tests/runtime-browser/playwright.config.js \
  tests/runtime-browser/tests/hot-binding-limits.spec.js --workers=1
```

Maven passed in 4.832 seconds: 92 core, 17 React and 7 Elm JVM tests. The runtime
bundle built, and both Chrome checks passed in 1.2 seconds. The first attempt
exposed only fixture defects: the error assertion omitted TeaVM's explicit
JavaScript-error prefix, and an async JSBody test helper lost its imported
alias in TeaVM's parser fallback. The final helper uses the existing public
`ReactTesting.act` Java API and contains no async JSBody syntax.

No full bench, mutation campaign, push gate or new interaction-pair credit was
run or claimed for this focused fixture change.
