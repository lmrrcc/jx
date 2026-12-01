# Fast development: resource delivery slice

1 December 2026. Implementation is local; qualification and publication are
separate. This slice does **not** complete the [approved plan](../approved-fast-dev-plan.md).

Implemented: bounded content snapshots, separate Java/resource/reload revisions,
CSS delivery without compilation or checkpoint capture, candidate stylesheet
loading before replacement, relative resource namespaces retaining two snapshots,
explicit HTML/bootstrap reload, conservative deletion failure/recovery, SSE with
polling recovery, and rejection of superseded Maven results. No application Java
object crosses a generation boundary.

The Chrome resource test performs five warm-up edits followed by 100 measured
edits. It checks the retained DOM node, counter value, focus, absence of hot
capture/dispose/restore calls, and unchanged Maven build invocation count. It
also checks missing-file recovery and relative CSS imports/image URLs. The test
writes `resource-timings.json` under `tests/hot-reload/test-results`; Verify uploads
it as `fast-dev-resource-timings`, including on successful runs. End-to-end
durations use the test process's monotonic clock; browser durations use the
browser clock independently. No timestamps from different processes are
subtracted. Cold startup is excluded from these warm samples.

Local resource run: macOS 26.5.1 arm64, Corretto 25.0.4.1, Node 26.3.0,
Chrome 158.0.8127.37. The 100 post-warm-up samples measured p50 113.56 ms,
p95 115.82 ms and maximum 131.68 ms. Process-start to server readiness was
4,554.76 ms, reported separately; this is not a cold-cache onboarding time.
The resource test, including relative imports and explicit HTML reload, passed.
These numbers qualify this Counter journey only, not the planned starter,
Todo/100-component timing matrix or a general performance guarantee.

The existing Java/Counter and Todo journeys exercise compile-error recovery,
typed state transfer, focus/draft retention and absence of HTTP replay. A separate
browser test edits during a Maven build and verifies that its superseded revision
is discarded. JVM tests cover content classification, atomic resource publication,
size/path ownership constraints inherited by publication, and SSE delivery.

The subsequent [persistent worker implementation](../decisions/0010-persistent-development-worker.md)
adds `jx.devMode=auto|fast|maven` and the React starter in `examples/react-starter`.
Remaining work includes the original-loop Counter/Todo/100-component baseline
with all stage timings; full CSS dependency validation, root-relative assets,
standalone image elements and graph-aware deletion; typed HTTP contract/client/adapter generation;
the project generator; Spring process ownership; editor buffer integration; and
the final R-31 gate. Unsupported project configurations still launch
Maven. No general starter/Java latency guarantee, general asset compatibility, release
publication, or overall roadmap completion is claimed.
