# React-owned development text updates

The persistent compiler reduced warm starter updates to hundreds of milliseconds.
The request for roughly 45 ms updates needs a shorter path for common edits. JX
now distinguishes static markup text data from changes that require compiling Java.

Development compilation emits typed `jx.internal.DevelopmentText` descriptions
for nonempty text under ordinary DOM elements in directly returned functional
component markup. The React adapter renders these through a small native React
component using `useSyncExternalStore`. React owns reconciliation and text escaping;
the development client never edits DOM text behind React's back. Production
compilation emits the original string children, with no text store or subscriptions.

Eligibility is deliberately narrow. The compiler parses the Java syntax to identify
direct returns from annotated functional render methods. Helper inputs, component
children, interpolations, attributes, custom elements, class components, and special
tags (`script`, `style`, `textarea`, `title`, `select`, `option`) are excluded. This
prevents treating a view that Java may inspect or transform as independent text.
Adding/removing child positions, making a text slot empty, changing Java, or changing
any excluded input requires compilation. Entities and whitespace use the same
normalization as ordinary lowering.

An immutable text plan contains opaque source-slot IDs, values, and a length-framed
SHA-256 fingerprint of all remaining source content. A candidate must match the
successfully published plan's structure and every watched non-JX input. Its source
bytes must match the watcher snapshot, and superseded candidates are discarded.
The planner does not replace Java type checking: only a successfully compiled and
published structure establishes a baseline. Invalid markup retains the old app.

Text updates, like CSS updates, modify data in the current compiled generation.
They do not load dependency bytecode or invoke javac code generation, TeaVM or
esbuild. POM, Java and tooling-file changes disqualify the data path. Dependency JAR
content fingerprints remain checked on every compiler build; changing an external
JAR does not silently replace the code of an already-running text/CSS generation.

The loopback server retains only the latest bounded text snapshot: at most 4,096
slots and 65,536 UTF-16 value characters. SSE and polling carry the complete data
with its compiled-generation number and text revision, so reconnecting or newly
opened tabs recover without a retained event queue. A complete code publication
clears old text data. The browser validates the payload, batches store notifications
through React DOM, and acknowledges after two animation frames. One pending status
replaces older pending work while an update is applying. Text edits do not capture
checkpoints, replace the application root, or reuse objects across compiled
generations. Subscriptions belong to mounted text components and unsubscribe on
unmount.

The content watcher keeps same-size/same-timestamp detection. Its interval adapts
to approximately nine times the previous scan duration, bounded between 2 ms and
1 second, so larger projects back off instead of scanning continuously. Text needs
two consistent observations; compiler/resource changes retain their 50 ms settling
window. This is an optimization for small local projects, not a 45 ms guarantee for
arbitrary source changes or machine load.

The browser suite measures text and Java separately: five warm-ups followed by
100 saves measured on the test process's monotonic clock through the browser's
post-commit acknowledgement. Text tests also retain DOM identity, focus and hook
state, verify independent tabs and initial-page recovery, reject malformed markup,
render HTML-looking text literally, and prove a Java handler edit recompiles and
changes behavior. Compiler tests cover exclusions, exact fingerprints, bounded
payloads, production output and original-source diagnostics.
