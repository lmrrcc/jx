# JX language and compiler contract

JX adds markup expressions to Java 25 compilation units. The compiler scans Java
lexical contexts, parses markup recursively, uses javac's syntax trees for Java
declarations, and generates readable Java. It does not evaluate application code.
The [counter application](../examples/counter-app/src/main/jx/jx/example/counter/)
is a compiling consumer of this contract.

Inside element or fragment children, `<!-- ... -->` is a markup comment: its
contents are neither rendered nor interpreted as Java. Comments do not change
the text on either side. Unterminated comments report `JX015` at the opening
delimiter. Java comments and comment-like strings inside Java or quoted attribute
values keep their ordinary meaning; markup comments are not attribute syntax.

## Components and properties

A component is a non-generic top-level class annotated with `@jx.Component`
(normally imported as `@Component`). This annotation is independent of Spring's
`org.springframework.stereotype.Component` and does not enable dependency injection.
The functional form declares exactly one `public static View render()` method, or a
`public static View render(Props props)` method with a public nested record:

```java
import jx.Component;
import jx.Hooks;
import jx.State;
import jx.View;

@Component
public final class Counter {
    public record Props(int initial, String label) {}

    public static View render(Props props) {
        State<Integer> count = Hooks.useState(props.initial());
        return <button onClick={event -> count.update(previous -> previous + 1)}>
            {props.label()}: {count.value()}
        </button>;
    }
}
```

`<Counter initial={0} label="Count" />` constructs the typed record in its
declared field order and references the generated `Counter.JX` descriptor.
React invokes the render function. A parent does not call a child's render method
during lowering. `JX` is a reserved static field name.

A functional component may return `null` to produce no DOM output. It remains
mounted: its hook state and effects survive until its parent removes the component
or changes its identity. Returning null does not suppress thrown render errors.

### Native class components

A public, concrete `@Component` class may directly extend
`ClassComponent<Props, Model, Snapshot>` or `PureComponent<Props, Model, Snapshot>`.
It declares public, non-generic nested `Props` and state records, a public constructor
taking Props, and a public **instance** `render()` method:

```java
@Component
public final class Counter extends ClassComponent<Counter.Props, Counter.Model, Void> {
    public record Props(int initial) {}
    public record Model(int count, String note) {}

    public Counter(Props props) { super(props, new Model(props.initial(), "ready")); }

    private void increment() {
        setState((pending, nextProps) -> statePatch().withCount(pending.count() + 1).build());
    }

    @Override public View render() {
        return <button onClick={event -> increment()}>{state().count()}</button>;
    }
}
```

The generated `Counter.JX` is a native `ClassComponentType`; React constructs the
class instance and owns its state queue. The compiler also generates checked field
schemas and an immutable `StateUpdate` builder. `statePatch().withNote(null).build()`
sets just `note` to null, while an omitted field retains its value. Setting a field
twice in one builder fails explicitly. A builder setter is `with` plus the field
name with its first character uppercased; colliding names such as `count`/`Count`
are rejected. Private lazy metadata permits the builder in an authored static
initializer, without relying on the position of the generated `JX` field.

`<Counter initial={2} key="counter" ref={counterRef} />` accepts a checked
`ClassRef<Counter>` separately from Props. A full Props spread may accompany both
`key` and this class ref. Functional component refs remain ordinary Props fields.
Keys retain their existing nullable `String` contract. Class refs expose the Java
peer after commit and clear on unmount; use a checked decoder when constructing one.

The generated schema supports `byte`, `short`, `char`, `int`, `long`, `float`, `double`, `boolean`, their
boxed forms, `String`, and reifiable named/array reference types. References are
nullable and preserve identity. Primitive fields reject null; the runtime's exact
JavaScript-number policy still applies to `long`. Small integer ranges are checked
before native decoding; `char` maps to exactly one UTF-16 code unit. See the
[small scalar contract and qualification](evidence/class-small-scalars.md).
General parameterized fields, generic classes/records and indirect component inheritance
are outside this slice. Primitive arrays remain reference values. The explicit
state-only Presence form below is a separate supported schema shape.

### Explicit nullable and sparse class state

R-28-03h4 passes five new compiler tests and eight focused React/JX projects;
full integration and publication qualification remain pending.
`@jx.NullableState` opts a direct `@Component` class into null aggregate state:

```java
@Component
@NullableState
public final class Panel extends ClassComponent<Panel.Props, Panel.Model, Void> {
    public record Props(String title) {}
    public record Model(Presence<Integer> count, Presence<String> note) {}
    public Panel(Props props) { super(props, null); }
    public void begin() { setState(statePatch().withCount(1).build()); }
    public void clearNoteValue() { setState(statePatch().undefinedNote().build()); }
    public View render() {
        return <p>{state() == null ? "Not started" : state().count().toString()}</p>;
    }
}
```

The marker never infers permission from a constructor body and does not make
props nullable. Use it only on a direct top-level class component; lifecycle
pending/previous state arguments can then be null. A `Presence<T>` state field
uses a native optional property and distinguishes absent, own undefined and a
defined value (including null for the supported reference value types).
`T` follows the supported boxed scalar/String/reifiable reference/array rules;
raw, wildcard and nested parameterized forms fail with a source diagnostic.

The generated `withCount(Integer)` sets a defined value. `undefinedNote()`
assigns own undefined; omitting a setter leaves the existing property unchanged.
There is no generated deletion operation or setter for a null aggregate.
Ordinary fields and required props retain their checks. Generated builder
collisions fail before Java generation. An explicit typed `StateCodec` can preserve
nullable aggregate and sparse state through the existing conservative checkpoint
journal. The annotation does not generate a codec or relax commit/owner checks;
complete hidden/Pure/preflight behavior remains separate R-28-04 work.
See [the source contract and qualification](evidence/class-sparse-authoring.md)
and the authored [normal](../tests/conformance/src/main/jx/jx/conformance/cases/AuthoredSparse.jx)
and [Pure](../tests/conformance/src/main/jx/jx/conformance/cases/AuthoredSparsePure.jx) consumers.

### Class lifecycle declarations

Declared mount, update, unmount, snapshot and should-update overrides enable those
existing runtime callbacks. `PureComponent` supplies shallow comparison by default.
An explicit should-update override takes precedence, including the typed three-
argument context policy; React emits its normal development warning. Prefer
`ClassComponent` for new custom policies. React still bypasses a false policy for
force updates and changed context. The compiling
[PureContextPolicy.jx](../tests/conformance/src/main/jx/jx/conformance/cases/PureContextPolicy.jx)
and [PureLegacyPolicy.jx](../tests/conformance/src/main/jx/jx/conformance/cases/PureLegacyPolicy.jx)
exercise both signatures. Unsupported lifecycle declarations fail with `JX111`; schema
and authoring constraints use `JX110`; hook-looking calls in native classes use
`JX201`. Hooks belong to function components. Reserved native field names and
generated members (`JX`, `StateUpdate`, `statePatch`, `__JxMetadata`) are rejected.

Direct class declarations can also compose native context and error lifecycles.
A `public static final Context<T> contextType` requires a public constructor
`ComponentName(Props props, Supplier<T> context)`; the supplier reads the current
native context. Public static `getDerivedStateFromProps(Props, Model)` and
`getDerivedStateFromError(Throwable)` return `StatePatch<Model>`, or null for no
derived update. They are pure render-phase calculations. A public/protected
`componentDidCatch(Throwable, ComponentErrorInfo)` override reports errors after
React commits the fallback. The compiler validates these signatures and composes
the existing typed runtime descriptor; it does not add another rendering system.
See the compiling
[AuthoredLifecycle.jx](../tests/conformance/src/main/jx/jx/conformance/cases/AuthoredLifecycle.jx)
consumer for context, partial derivation and error recovery together.

A context-aware class can declare a public/protected three-argument
`boolean shouldComponentUpdate(Props nextProps, Model nextState, T nextContext)`.
The third type must match `Context<T> contextType`. This is a generated descriptor
policy, not an override of a three-argument method on `ClassComponent`; omit
`@Override` on this overload. If the ordinary two-argument override is also
declared, the typed three-argument policy takes precedence. Keep the decision
pure and use its arguments for pending values; instance accessors still expose
the current values. See
[AuthoredContextPolicy.jx](../tests/conformance/src/main/jx/jx/conformance/cases/AuthoredContextPolicy.jx)
for a compiling consumer. A class extending `PureComponent` may also declare the
two-argument override or typed three-argument policy; the custom decision replaces
the normal shallow comparison and React's development warning is preserved.
The compiling
[ClassPurePolicy.jx](../tests/conformance/src/main/jx/jx/conformance/cases/ClassPurePolicy.jx)
consumer demonstrates both forms. Pure classes without a custom policy retain
their normal native comparison.

The three deprecated lifecycle methods and their `UNSAFE_` forms may also be
declared directly. Each must be one public/protected, non-static, non-generic
`void` method: mount takes no arguments, receive-props takes `Props`, and
will-update takes `Props, Model`. A context-aware class may additionally append
its exact `Context<T>` value type to a receive/update signature:

```java
protected void UNSAFE_componentWillReceiveProps(Props next, String nextContext) {
    // Current values stay on the peer; arguments describe the pending update.
}
```

The typed overload is a descriptor policy, so omit `@Override` on it. If its
ordinary override is also declared, the typed overload takes precedence for that
spelling only. The deprecated and `UNSAFE_` spellings remain independently
enabled. Generated descriptors preserve native `defaultProps`, context and all
other class options. React owns warnings, queued state and suppression by modern
derived-props/snapshot APIs. These are render-phase callbacks, not effect or
commit notifications; do not schedule state from will-update callbacks.
See [AuthoredLegacy.jx](../tests/conformance/src/main/jx/jx/conformance/cases/AuthoredLegacy.jx),
[AuthoredLegacyPure.jx](../tests/conformance/src/main/jx/jx/conformance/cases/AuthoredLegacyPure.jx)
and their [evidence](evidence/class-legacy-lifecycles.md#direct-jx-authoring--r-28-03h2b).

[AuthoredCounter.jx](../tests/conformance/src/main/jx/jx/conformance/cases/AuthoredCounter.jx),
[AuthoredPure.jx](../tests/conformance/src/main/jx/jx/conformance/cases/AuthoredPure.jx)
and their [parent](../tests/conformance/src/main/jx/jx/conformance/cases/ClassAuthoring.jx)
are compiling consumers. Native editor qualification, remaining class options
and state-preserving class hot replacement remain separate roadmap work; hot
replacement currently resets class state. See the
[authoring decision](decisions/0006-java-class-components.md#r-28-02a-authoring-decision--25-november-2026).

### Memoized components

`@jx.Memo` on a component is React's `memo`: when the parent renders again and the
props are equal, React keeps the previous output and does not call `render`.

```java
@Component
@Memo
public final class Row {
    public record Props(String label, int tick) {}

    // Optional. Without it every Props field is compared.
    public static boolean arePropsEqual(Props previous, Props next) {
        return previous.label().equals(next.label());
    }

    public static View render(Props props) { return <p>{props.label()}</p>; }
}
```

The generated comparison tests each field with `ComponentType.sameValue`, which is
the bridge's native scalar comparison: strings/characters, booleans and boxed
primitive numbers compare by value across compatible boxed types. NaNs match;
positive and negative zero differ. Long values outside the native exact-integer
range retain exact Java Long equality; they are not thereby valid native number
bindings. Other objects, including arbitrary-precision numbers, compare by
identity. A new list, record or lambda on
each parent render therefore defeats the memo, as in React; keep such values stable
with `Hooks.useMemo` or `Hooks.useCallback`. A comparison must be pure. State,
context and hot updates still render a memoized component. A descriptor written by
hand is memoized with `ComponentType.memo(comparison)`.

### Pre-release component naming migration

Use `import jx.Component;` and `@Component` for new declarations. The original
`@JxComponent` spelling remains a deprecated source-compatible alias; both forms
generate the same component metadata. The original implementation prompt is a
historical specification and retains its original examples.

The runtime descriptor previously named `jx.Component<P>` is now
`jx.ComponentType<P>`, leaving `Component` available for the annotation. Handwritten
descriptor declarations and constructors must use `ComponentType`; rebuild generated
sources and dependent modules together. For example:

```java
public static final jx.ComponentType<Props> JX =
    new jx.ComponentType<>("example.Counter", Counter::render);
```

This descriptor rename is a pre-release source/binary API change. Only the old
annotation spelling retains compatibility. An explicit Spring or other `Component`
import is not interpreted as a JX annotation; use `@jx.Component` when qualification
is necessary.

Every record field is required. Unknown, missing, and duplicate properties are
compiler errors. javac checks property value types and functional interface
signatures. Attributes can appear in any order. Boolean shorthand means `true`.

### Optional props and defaults

A Props field marked `@jx.OptionalProp` may be omitted in markup. For functional
components and classes without native `defaultProps`, an omitted field
receives Java's default for its type (null, zero or false); the record's compact
constructor supplies any other default:

```java
public record Props(@OptionalProp String label, @OptionalProp String tone) {
    public Props { if (label == null) label = "default label"; }
}
```

`<Badge />` then renders with the default label. This Java constructor also replaces
an explicit null; JavaScript's undefined defaulting is a different operation. A null attribute value,
such as `data-tone={props.tone()}` here, adds no attribute.

A native class may instead declare `public static final ClassProps<Props> defaultProps`
using its generated `propsInput()` builder. In that form, omitted `@OptionalProp`
fields remain absent until React resolves the constructor's native defaults;
explicit null, zero, false and empty strings are retained. Every optional field
must have a defined default (including null for a nullable type), validated when
the descriptor initializes. Unmarked fields still produce a missing-prop diagnostic.
The builder is safe during static initialization and also supports typed raw
input through `Views.classPropsView`. The [native default-props contract](evidence/class-default-props.md)
contains the complete example, schema ownership, cloning semantics and current scope.

### Spread

`{...value}` between properties is the typed form of a JSX spread.

- On an element the value is an `Attributes`. Spreads and written attributes apply
  in source order and the later one wins: `<a title="x" {...shared}>` takes the
  title from `shared`, `<a {...shared} title="x">` keeps `x`.
- On a component the value is its whole Props record: `<Label {...props} />`. It
  must be the only property besides `key` (and `ref` on a native class), because a record cannot be merged field
  by field; build the value in Java instead.

### Generic components

A component can be generic in its Props. Declare the type parameters on the record
and on `render`; the component class itself stays non-generic:

```java
@Component
public final class TypedList {
    public record Props<T>(List<T> items, Function<T, String> label) {}

    public static <T> View render(Props<T> props) {
        return <ul>{props.items().stream().map(item -> <li>{props.label().apply(item)}</li>).toList()}</ul>;
    }
}
```

`<TypedList items={names} label={name -> name.toUpperCase()} />` infers `T` from
the property values, and javac checks the lambdas against it.

Component lookup supports the current package, explicit imports, wildcard imports,
and fully qualified names. All component declarations used in markup must be
included in the source batch. Importing component metadata from dependency JARs
is not implemented. Explicit Java React bindings can be passed to
`Views.component(...)` inside an interpolation.

A component can declare a property named `children` with type `View` (or another
type accepting a `View`). Nested markup is supplied as one fragment. Declaring
both a children attribute and nested content is an error. An empty nested body
does not supply a missing required children property; pass `children={Views.fragment()}`
explicitly.

`key` is reserved component identity metadata, typed as a nullable Java
`String`, and is not a Props field. Keep keys stable among siblings in a dynamic
list. React owns keyed reconciliation. Unkeyed collection entries and duplicate
keys follow React's warnings and behavior; the compiler does not prove uniqueness
of computed keys.

### Refs

`ref` on an element takes a `DomRef` or a `RefCallback`:

```java
DomRef input = Hooks.useDomRef();
RefCallback measure = Hooks.useCallback(node -> {
    observe(node);
    return () -> stopObserving(node);   // runs when the node is removed
}, Dependencies.none());
return <><input ref={input} /><p ref={measure}>text</p></>;
```

A callback that returns null is called again with a null element on removal, as
in React. React compares refs by identity: a lambda written inline is a new
callback on each render and is detached and attached again each time.
`DomElement` offers `focus`, `value`, `setValue`, `tagName` and `textContent`.

As in React 19, `ref` is an ordinary prop of a component. Declare it as a Props
field, typed `DomRef` to hand an inner element to the parent, or `Ref<Handle>`
to publish chosen operations with
`Hooks.useImperativeHandle(props.ref(), () -> handle, dependencies)`. There is no
separate `forwardRef`. A ref object may also be created outside a component with
`new DomRef()` or `new Ref<>(initial)`, which is React's `createRef`.

`jx.Children` is the typed counterpart of React's `Children` for a `View children`
prop: `count`, `toList`, `map`, `forEach` and `only`. `Views.cloneElement(element,
extra, children...)` copies a DOM element view with attributes merged over it and,
when given, new children. `Views.isValidElement(value)` is React's `isValidElement`.

For programmatic component copies, `Views.componentView(descriptor, props)` keeps
the Java props type. `Views.cloneElement(original, props -> replacement)` creates
a new description with the same descriptor and key; a null updater keeps the
original props object. Children and functional refs are fields of that props
value, so retain or replace them explicitly in the replacement constructor.
`cloneElementWithKey` additionally accepts a non-null replacement key (null keeps
the old key). Class descriptions have a four-argument `cloneElement` overload
whose final argument explicitly replaces the class ref, with null removing it.
Only React's subsequent commit attaches or detaches refs. Use the typed Java
factory inside `.jx` when these operations need the props type; a description
already widened to `View` has no dynamically recoverable generic schema.
The [component-copy evidence](evidence/component-clones.md) tracks qualification
and the remaining inferred-markup/opaque-element scope.

As in React, every child written in markup keeps one position among its siblings.
A null or boolean child renders nothing but holds its place (`View.Empty`), and a
collection child, such as the list from `stream().map(...).toList()`, is one
position whose items are matched by `key` (`View.Items`). A component written after
`{shown ? <Banner /> : null}` or after a list therefore keeps its state when the
condition flips or the list grows. Give the items of a collection a `key`; React
warns in development when they have none. `Children.count` counts empty positions
and looks through collections; `Children.toList` leaves empty positions out.

Records are shallowly immutable. Application authors must defensively copy mutable
collections and nested values when props ownership requires immutable snapshots.

## Markup expressions

Supported forms include:

```java
<main class="page"><h1>Hello</h1></main>
<input disabled />
<svg viewBox="0 0 20 20"><path strokeWidth={2} d="M0 0L20 20" /></svg>
<><span>First</span><span>Second</span></>
<Panel title="Content"><Counter initial={0} label="Nested" /></Panel>
condition ? <span>Ready</span> : null
items.stream().map(item -> <Counter key={item.id()} initial={0} label={item.label()} />).toList()
```

Markup may appear in Java expression positions, including returns, parentheses,
ternaries, lambda bodies, and expressions nested within markup braces. Normal Java
strings, character literals, text blocks, comments, comparisons, generic type
arguments, and method references are retained. Conditions use Java typing: a
boolean-and-View expression is invalid Java.

Lowercase names are intrinsic HTML/SVG tags; uppercase or dotted names are
components. All tags require an explicit matching close or `/>`, including HTML
void elements. Fragments use `<>...</>`. A Java interpolation uses balanced braces.
An empty interpolation is an error; comments alone do not constitute a Java value.

The compiler limits each source snapshot to 4 MiB of UTF-16 content and markup /
interpolation nesting to 128 levels. Incomplete documents yield an original-source
diagnostic. Editor services can retain metadata from other valid documents.

## Text, children, attributes, and escaping

A single-line text node retains its spaces. For multiline text, indentation is
removed from interior lines, trailing layout spaces are removed before newlines,
empty layout lines are discarded, and remaining lines are joined with one space.
Use a Java string interpolation for exact whitespace, such as `{" "}`.

Text and quoted attribute values decode `&amp;`, `&lt;`, `&gt;`, `&quot;`,
`&apos;`, `&nbsp;`, and valid decimal/hexadecimal numeric entities. Escape a
literal ampersand; unknown entities are errors. Literal markup delimiters can use
entities or Java string interpolations. Quoted markup values are strings; Java
backslash escapes belong inside a Java expression, not a markup quoted value.

`Views` normalizes children as follows:

| Java value | Rendering |
| --- | --- |
| null or boolean | No child |
| String, Character, Number | Text, escaped by React |
| View | Its declared view |
| Iterable or object array | Recursively flattened children |
| Other objects or primitive arrays | Explicit runtime error |

A Java string containing HTML remains text. Raw HTML is not accepted by the ordinary
attribute API. The one explicit way in is React's `dangerouslySetInnerHTML` with a
`RawHtml` value, on an element without children:

```java
<div dangerouslySetInnerHTML={RawHtml.unsanitized(markup)} />
```

Nothing is escaped or sanitized. Markup that contains text from a user or a request
lets that source run script in the page; pass only markup the application wrote or
a sanitizer cleaned. A plain string is a compile error there. Children need finite, bounded collections; streaming an unbounded
Iterable is not a rendering contract.

HTML attributes otherwise use React DOM spelling. Every attribute name and event handler name in React DOM's
own tables and every HTML and SVG element is exercised by a generated bench case and
compared with React. `class` aliases `className`
and `for` aliases `htmlFor`; specifying both aliases is a duplicate error.
Use names such as `tabIndex`, `readOnly`, `viewBox`, and `strokeWidth`.
`data-*` and `aria-*` names retain their spelling. Boolean attributes use Java
booleans. `style` accepts the typed `Style` API. `ref` on intrinsic elements
accepts `Hooks.useDomRef()`; it is React metadata, not a string DOM attribute.
DOM event names such as `onClick` target `EventHandler`, so lambda parameters
are typed. Event strings are rejected. A handler receives one `jx.Event`, whose
accessors cover every event family: type and targets, modifier keys, keyboard,
mouse and pointer, wheel, touch lists, composition text, clipboard and drag data,
animation and transition names. An accessor that does not apply to the event
returns an empty value; file snapshots additionally enforce an explicit count
budget. Read values inside the handler. Capture
handlers use React's names, such as `onClickCapture`. Other attribute values must be scalar or
an explicitly supported typed value. These runtime checks do not constitute a
complete static HTML attribute schema.

`Event.bubbles()`, `cancelable()`, `eventPhase()` and `isTrusted()` expose React's
dispatch metadata. `isDefaultPrevented()` and `isPropagationStopped()` query
React's own dispatch object; stopping propagation does not cancel a default
action. React records a `preventDefault()` call even for a noncancelable native
event, so a true predicate alone does not prove that the browser canceled its
action. Read these values inside the handler. Browser provenance is informational,
not server authorization. Existing custom adapters inherit `isDefaultPrevented()`
from their `defaultPrevented()` implementation; the other new methods throw
`UnsupportedOperationException` until the adapter implements them.
The [functional Java consumer](../tests/conformance/src/main/jx/jx/conformance/cases/EventDispatch.jx)
and [differential evidence](evidence/event-dispatch.md) cover native capture/bubble
ordering, synthetic versus trusted dispatch, and independent subsequent events.

The built-in adapter returns the same Java `EventTarget` for the same native DOM
node within one TeaVM generation. For example, `event.target() == event.currentTarget()`
can distinguish a direct event from one received by its ancestor. An element
replaced under the same HTML id has a different identity. Retaining a target
reference also retains that node; release it with its owner and do not transfer it
through hot checkpoints. [The target identity regression](evidence/event-target-identity.md)
also covers capture/bubble and related focus targets.

### Files selected, dropped or pasted

Capture file membership while the handler is running:

```java
List<FormData.File> selected = event.target().files(8);
List<FormData.File> transferred = event.transferFiles(8);
```

Each method returns an immutable ordered snapshot, without loading file bytes.
A negative count budget or a selection exceeding it throws
`IllegalArgumentException`; the selection is never silently truncated. Empty or
unrelated browser sources return an empty list. A form control named `files`
does not turn its parent form into a file input. Browser protected-transfer rules
still apply; capture from the drop or paste handler, not from a later event.

The snapshot survives input/transfer-list changes. Its `FormData.File` handles
share the same native identity cache as form submissions and belong to the current
TeaVM generation. Read bytes explicitly with `file.readBytes(maxBytes)`; retain
only the handles the application needs, and do not place them in portable hot
checkpoints. Names and MIME types remain untrusted metadata. Existing custom
`Event`/`EventTarget` adapters remain source-compatible; the new default methods
throw `UnsupportedOperationException` until those adapters implement file support.

The [Java-only consumer](../tests/conformance/src/main/jx/jx/conformance/cases/EventFiles.jx)
and its [ownership helper](../tests/conformance/src/main/java/jx/conformance/FileEventSession.java)
show deferred reads and stale-result/disposal guards. Qualification and remaining
limits are recorded in [the evidence](evidence/event-file-snapshots.md).

## Hooks and source diagnostics

Hooks belong to mounted component instances. `State.value()` is the current
render's immutable snapshot; setters schedule future rendering. Functional
updaters queue in order. Effects and external operations belong outside render.

`Hooks` offers React's hooks under their own names. Beyond state, effects, refs,
memo, context, external stores and ids:

- `useReducerLazy(reducer, initial)` computes the first state once per mount, like
  the third argument of React's `useReducer`.
- `useInsertionEffect` runs before layout effects and before the DOM changes.
- `useEffectEvent` takes a `Runnable` or a `Consumer` and returns an action that
  always runs the latest render's callback, so an effect can call it without
  depending on what it reads.
- `useDebugValue(value)` and `useDebugValue(value, format)` label a custom hook in
  React DevTools.
- `useTransition()` returns a `TransitionState`: `pending()`, `start(action)` and
  `startAsync(...)`. An asynchronous action either returns a `Promise`, usually
  `startAsync(() -> Async.run(() -> { ... }))`, or takes a completion callback,
  `startAsync(done -> ...)`; the transition stays pending until the promise is
  settled or the callback is called.
  `React.startTransition(action)` in `jx.react` is the standalone form.
- `use(promise)` returns the value of a `Promise` or suspends the component, and
  `use(context)` reads a context. Unlike other hooks, `use` may be called in a
  condition or a loop. See Asynchronous functions below.
- `useDeferredValue(value)` and `useDeferredValue(value, initial)` return the
  previous value while a render with the new one is prepared.
- `useImperativeHandle` is described under Refs.

`React.portal(target, children...)` is React's `createPortal`: the children render
into another DOM element, taken from a `DomRef` or `React.documentBody()`, while
context and event bubbling still follow the React parent. `React.flushSync(action)`
commits the updates made in `action` to the DOM before it returns.

`React.activity(visible, children...)` is React's `Activity`: hidden children keep
their state and DOM while their effects are cleaned up. `React.viewTransition(children...)`
is `ViewTransition`; `React.viewTransition(options, children...)` adds a name and
animation classes, and `React.addTransitionType(type)` labels the running
transition. The event callbacks of `ViewTransition` are not offered.

`Resources` in `jx.react` offers React DOM's resource hints: `preconnect`,
`prefetchDNS`, `preload`, `preinit`, `preloadModule` and `preinitModule`. React
deduplicates equivalent hints and includes server-rendered hints in its HTML.
`Resources.Options` carries the optional settings. Responsive image preloads use
the source set and sizes to choose a browser candidate and identify an equivalent
hint:

```java
Resources.preload("/images/hero.jpg", Resources.Options.as("image")
        .withImageSources("/images/hero-small.jpg 640w, /images/hero-large.jpg 1280w", "100vw")
        .withReferrerPolicy("no-referrer"));
```

These methods return new immutable options. Null omits a setting; image-specific
settings require `as="image"`. The browser interprets the candidate syntax and
referrer policy. The existing seven-argument `Options` constructor continues to
work and omits the three new settings. See [React's preload contract](https://react.dev/reference/react-dom/preload).

`React.mount` and `React.mountStrict` take an optional `React.RootOptions`:
`withIdentifierPrefix` for the ids of `useId`, and `withCaughtError`,
`withUncaughtError` and `withRecoverableError` for React's root error callbacks.
Each callback receives a `RootError` with the Java exception and the component
stack. Supplying `withUncaughtError` replaces React's default report to the browser.

`ReactServer.renderToString(view)` and `ReactServer.renderToStaticMarkup(view)` in
`jx.react` are React's synchronous server renderers. They need no document: the
compiled application is started in a Node host and calls them there. Effects do
not run and handlers are not attached. `React.hydrate` and `React.hydrateStrict`
attach the same component to that HTML in the browser and keep its DOM nodes; the
first render must produce the same output as the server did. `ExternalStore.serverSnapshot()`
is the value a store shows on the server and during hydration.

`ReactServer.renderToPipeableStream(view, options)` and
`ReactServer.renderToReadableStream(view, options)` stream the HTML: content under a
`React.suspense` boundary that is not ready is sent after its fallback. The first
returns a `PipeableStream` with `shellReady()` and `allReady()` promises and
`pipe(sink)`, to a Java `HtmlSink` or a Node `Writable`; the second returns the
promise of a `ReadableStream` that wraps the web stream. `StreamOptions` carries
the identifier prefix, the bootstrap scripts and modules, and an error callback.

The Java `HtmlSink` overload returns `Promise<Void>` for **delivery**, resolving
after `end()` returns and rejecting if a write, end, or fatal renderer destruction
fails. Observe this promise: `shellReady()` and `allReady()` describe rendering,
not a successful response write. The original Java throwable is preserved. A
failed write receives no subsequent writes or `end`; abort may instead finish
successfully with Suspense fallbacks. A second `pipe` call rejects and leaves the
first destination alone. The sink is synchronous on Node's event loop and owns
any storage it accumulates; use the native `Writable` overload for asynchronous
I/O, backpressure and host-owned completion/error/close handling.

```java
StringBuilder html = new StringBuilder();
Promise<String> delivered = stream.pipe(new ReactServer.HtmlSink() {
    @Override public void write(String chunk) { html.append(chunk); }
    @Override public void end() {}
}).map(ignored -> html.toString());
```

This pre-GA return-type change preserves ordinary Java statement calls but changes
the binary method descriptor and any custom implementation of `PipeableStream`;
recompile consumers. Ignoring the returned promise also ignores delivery failure.
The compiling consumer is the conformance Node server's `collect` method.

`ReactStatic.prerender(view, options)` and `ReactStatic.prerenderToNodeStream(view, options)`
produce static HTML ahead of a request: they wait for every `React.suspense`
boundary, so the output has no fallbacks. Each returns a `Prerendering` with the
promise of the result (`prelude()`, `text()`) and `abort()`, which ends the wait
early and leaves a `postponed()` state to continue from.

That state is continued later, with the same view: `ReactServer.resume` and
`ReactServer.resumeToPipeableStream` stream the rest, and
`ReactStatic.resumeAndPrerender` and `resumeAndPrerenderToNodeStream` finish it as
static HTML. `Postponed.json()` and `Postponed.fromJson` store the state between
the two steps; only state that came from `json()` may be passed back.

`React.profiler(id, onRender, children...)` and `React.strictMode(children...)` in
`jx.react` are React's `Profiler` and nested `StrictMode`. They are view factories
called in an interpolation, for example `{React.strictMode(<Panel />)}`. As in
React, a nested `StrictMode` renders its children twice in development but repeats
their effects only when it mounts after its parent.

### Asynchronous functions, promises and Suspense

`jx.Promise<T>` is the counterpart of a JavaScript promise: it is settled once,
with a value or an error, and its callbacks (`whenSettled`, `map`, `flatMap`,
`recover`) run after the current browser job. `Promise.create(resolver -> ...)`
makes one; `React.promise(jsPromise)` and `React.thenable(promise)` in `jx.react`
convert from and to JavaScript promises for browser APIs.

`Async.run` is `async` and `Async.await` is `await`. The body is ordinary Java,
including loops and `try`/`catch`, and really suspends at each `await` while the
browser stays responsive:

```java
import static jx.Async.await;

Promise<String> title = Async.run(() -> {
    User user = await(loadUser(id));
    try {
        Team team = await(loadTeam(user.team()));
        return user.name() + " of " + team.name();
    } catch (IllegalStateException missing) {
        return user.name();
    }
});
```

- The body starts at once and runs to its first `await`, as in JavaScript. Started
  from inside another asynchronous function, it starts after the current browser job.
- A failed promise throws at `await`: unchecked errors as they are, checked
  exceptions wrapped in `AsyncException`. An exception that leaves the body rejects
  the promise that `Async.run` returned.
- `await` works only in Java code called from an `Async.run` body. It throws
  `IllegalStateException` in an event handler, an effect or rendering; start an
  asynchronous function there. It must not be called inside a callback that React
  or the browser runs synchronously, such as the action of `React.flushSync`; that
  misuse is not detected.
- Only methods that can reach an `await` are compiled as suspendable code. Calling
  `await` behind a widely used interface such as `Runnable` or `Supplier` makes
  every caller of that interface suspendable and the bundle larger; `Async.Body`
  and `Async.Action` exist to avoid that.

In a component, read a promise with `Hooks.use(promise)` under
`React.suspense(fallback, children...)`, React's `Suspense`. The promise must be
the same object on every render: create it outside rendering, or keep it in state
or a memo. A failed promise reaches the nearest `React.boundary`.

```java
{React.suspense(<p>Loading</p>, <Profile user={userPromise} />)}
```

### Form actions

A form's `action` and a submit button's `formAction` take a function in place of a
URL. It receives the submitted fields as `FormData` (`get`, `getAll`, `has` for
text, plus `getValue`, `getAllValues` and `entries` for typed text/file values),
runs inside a transition, and React resets the form's
uncontrolled fields afterwards:

```java
<form action={data -> result.set("saved " + data.get("name"))}>
```

- `FormAction.async(data -> Async.run(() -> { ... }))` is an asynchronous action;
  the form is pending until its promise is settled.
- `Hooks.useFormStatus()` in a component inside the form returns a `FormStatus`
  with `pending()`, `data()`, `method()` and nullable `action()` / `actionUrl()` alternatives. The action is the
  actual submitted function, including a submit button's override and an
  action-state dispatcher. Java actions preserve identity when crossing the
  native React boundary. A URL reported by React during an `onSubmit` transition
  is available through `actionUrl()`; `action()` remains null for that alternative.
  Idle forms expose neither. Read this
  snapshot during rendering; invoking an action is an event/transition operation.
- `Hooks.useActionState(action, initial)` and `useActionStateAsync` return an
  `ActionState`: `state()`, the `action()` to give to the form, and `pending()`.
  The action receives the previous state and the form data and returns the next
  state, or its promise in the asynchronous form.
- `Hooks.useOptimistic(value)` returns a `State` that shows `value`, or what was
  set inside a running transition or action until it ends. With an update function
  it returns a `ReducerState`.
- `React.startTransitionAsync(() -> promise)` is the standalone asynchronous
  transition, and `React.requestFormReset(form)` resets a form by hand.

`FormStatus` retains its three-argument constructor for source/binary call-site
compatibility. Adding action components intentionally changes record
patterns, structural equality and `toString` in this pre-GA API. Consumers using
record patterns must include both action components or use accessor methods.

The pinned React runtime reports a URL value during a prevented URL submission
with an async transition. This differs from the current
[useFormStatus documentation](https://react.dev/reference/react-dom/hooks/useFormStatus),
which describes the action as a function or null. JX preserves the observed URL
through its separate typed accessor; the differential consumer records that
behavior rather than coercing the reference value to null.

`ComponentType.lazy(name, () -> promiseOfComponent)` is React's `lazy`: the loader
runs once, when the component first renders, and the nearest `React.suspense`
shows its fallback until the promise is settled. `LazyComponent.of(name, loader)` is
the same with `retry()`, which forgets a failed load so that the next render tries
again.

To keep code out of the first download, the loader calls `LazyModules.load(url)` for
a second, separately compiled JX module and wraps the component it exports with
`React.binding`. Java objects do not cross between the two modules: props are
encoded into a plain JavaScript object on one side and decoded on the other, a
context of the host is not seen, and an exception arrives with its message but not
its type. See the [decision record](decisions/0005-lazy-module-boundary.md).

The compiler checks conventional `useX` calls in render/custom-hook methods for
placement inside branches, loops, callbacks, try/switch constructs, and after a
possible early return. These are conservative syntax checks. They do not analyze
arbitrary helper call graphs, prove render purity, verify effect dependencies, or
replace React lifecycle testing. Helpers named `useX` are treated as hooks by this
naming convention.

`JxCompiler.parse`, `compile`, and `check` expose immutable source snapshots,
syntax nodes, component/property ranges, generated Java, and source maps.
Offsets and columns are UTF-16; diagnostic lines and columns are one-based.
Copied Java expressions map character-for-character. Generated scaffolding maps
to its owning tag, attribute, or declaration.

The Maven `check` / `check-test` goals run javac with annotation processors
disabled and report errors at the original `.jx` position, for example:

```text
Counter.jx:12:18: error [compiler.err.prob.found.req] incompatible types: java.lang.String cannot be converted to int
```

Normal Maven Java compilation still runs afterward. Registering generated source
roots alone does not remap errors. Projects relying on annotation-generated Java
must make those generated sources available before this separate check.

Diagnostic maps are implemented and tested. TeaVM/esbuild JavaScript maps are
generated separately. Mapping JavaScript stack traces or debugger breakpoints
through generated Java back to the original `.jx` markup is not yet implemented.
