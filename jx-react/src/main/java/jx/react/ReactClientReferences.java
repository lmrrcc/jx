package jx.react;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import jx.ClientPropsContract;
import jx.ComponentType;
import jx.NativeClientPropsContract;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Native React client-reference boundary for an explicit shared props codec.
 * Use one exported component and one binding per stable application declaration.
 * The host owns Flight/SSR and its build allowlist. These adapters do not create
 * endpoints or authorize requests. All calls belong to the owning JavaScript
 * event loop; no Java value crosses a TeaVM generation.
 */
public final class ReactClientReferences {
    private ReactClientReferences() {}
    /** A component export owned by this Java generation. It retains its decoder
     * and descriptor while mounted/imported. It is not a portable checkpoint. */
    public static final class Export {
        private final String id, schema;
        private final JSObject function;
        private Export(String id, String schema, JSObject function) {
            this.id = id; this.schema = schema; this.function = function;
        }
        public String id() { return id; }
        public String schema() { return schema; }
        /** Borrowed native function, for explicit React interop in this generation. */
        public JSObject nativeValue() { return function; }
    }
    /** Bind the original Flight client reference without invoking it on the server.
     * Props are encoded only when React renders this binding. ID/schema and payload
     * bounds are checked before the receiving component's decoder is called. */
    public static <P> ComponentType<P> bind(ClientPropsContract<P> contract, JSObject reference) {
        Objects.requireNonNull(contract); Objects.requireNonNull(reference);
        String schema = contract.props().schema();
        requireFunction(reference);
        return React.binding(contract.id(), reference, props -> {
            stable(contract, schema);
            return envelope(contract.id(), schema, contract.encode(props));
        });
    }
    /** Export a real Java component with an explicit pure adapter from shared props
     * to its authored props record. Neither the component nor the adapter is invoked
     * by this method; React invokes them during rendering. Original codec/adapter
     * exceptions propagate to React's normal error handling. */
    public static <P,Q> Export export(ClientPropsContract<P> contract, ComponentType<Q> component,
            Function<P,Q> adapt) {
        Objects.requireNonNull(contract); Objects.requireNonNull(component); Objects.requireNonNull(adapt);
        String schema = contract.props().schema();
        JSObject function = React.exportComponent(component, props -> {
            stable(contract, schema);
            String payload = decodeEnvelope(props, contract.id(), schema);
            return adapt.apply(contract.decode(payload));
        });
        return new Export(contract.id(), schema, function);
    }
    /** Bind a shared native-slot contract. Only its data projection is encoded as a string;
     * React's actual Flight protocol carries declared children, server references and promises.
     * Native values are generation-owned and must never enter a checkpoint codec. */
    public static <P,D> ComponentType<P> bind(NativeClientPropsContract<P,D> contract, JSObject reference) {
        Objects.requireNonNull(contract); Objects.requireNonNull(reference); requireFunction(reference);
        return React.binding(contract.id(), reference, props -> NativeClientPropsBridge.encode(contract, props));
    }
    /** Export through an exact native-slot schema. Envelope fields and slot layout/kinds are
     * validated before data decoding or props adaptation. Direct child collections are bounded
     * to 4096 positions/64 levels and 1,048,576 UTF-16 code units of collection text. Native
     * objects are borrowed opaque nodes: React resolves deferred values or rejects invalid
     * objects at their actual rendered position. Their internals/resolved contents are not
     * eagerly traversed, so these collection bounds are not total React-tree limits. Server handles
     * wrap the original native references without invoking them or copying their metadata.
     * Promise slots preserve the exact native-promise/slot identity and decode bounded
     * codec values only after settlement. They do not cancel their producers. */
    public static <P,D,Q> Export export(NativeClientPropsContract<P,D> contract, ComponentType<Q> component,
            Function<P,Q> adapt) {
        Objects.requireNonNull(contract); Objects.requireNonNull(component); Objects.requireNonNull(adapt);
        contract.validate();
        JSObject function = React.exportComponent(component,
                props -> adapt.apply(NativeClientPropsBridge.decode(contract, props)));
        return new Export(contract.id(), contract.schema(), function);
    }
    /** Build one immutable module namespace for the generated ESM bootstrap. The
     * bounded list is copied; duplicate IDs are rejected. No application component
     * runs here. The returned native object retains only the declared exports and
     * their public metadata; it contains no server handlers or request context. */
    public static JSObject module(List<Export> exports) {
        var values = List.copyOf(exports);
        if (values.isEmpty() || values.size() > 1024) throw new IllegalArgumentException("Client module requires 1 to 1024 exports");
        JSObject module = newModule();
        for (var value : values) add(module, value.id, value.schema, value.function);
        return finish(module);
    }
    private static void stable(ClientPropsContract<?> contract, String schema) {
        if (!Objects.equals(schema, contract.props().schema())) throw new IllegalStateException("Client props schema changed after binding");
    }
    @JSBody(params = "value", script = "if (typeof value !== 'function') throw new TypeError('Client reference must be a native function');")
    private static native void requireFunction(JSObject value);
    @JSBody(params = {"id", "schema", "payload"}, script = "return {__jxClient: id, __jxSchema: schema, __jxProps: payload};")
    private static native JSObject envelope(String id, String schema, String payload);
    @JSBody(params = {"props", "id", "schema"}, script = """
        if (props === null || typeof props !== 'object') throw new TypeError('Invalid client props envelope');
        function field(name) {
          var item = Object.getOwnPropertyDescriptor(props, name);
          if (!item || !Object.prototype.hasOwnProperty.call(item, 'value') || typeof item.value !== 'string')
            throw new TypeError('Invalid client props field');
          return item.value;
        }
        var actualId = field('__jxClient'), actualSchema = field('__jxSchema');
        if (actualId.length > 128 || actualSchema.length > 128 || actualId !== id || actualSchema !== schema)
          throw new TypeError('Client props contract differs');
        var payload = field('__jxProps');
        if (payload.length > 65536) throw new TypeError('Client props payload exceeds limit');
        if (Reflect.ownKeys(props).some(function(key) { return key !== '__jxClient' && key !== '__jxSchema' && key !== '__jxProps'; }))
          throw new TypeError('Unexpected client props field');
        return payload;
        """)
    private static native String decodeEnvelope(JSObject props, String id, String schema);
    @JSBody(script = """
        var byId = Object.create(null), metadata = new WeakMap();
        return {byId: byId, add: function(id, schema, fn) {
          if (Object.prototype.hasOwnProperty.call(byId, id)) throw new TypeError('Duplicate client export ID');
          byId[id] = fn; metadata.set(fn, Object.freeze({id: id, schema: schema}));
        }, describe: function(fn) { return metadata.get(fn) || null; }};
        """)
    private static native JSObject newModule();
    @JSBody(params = {"module", "id", "schema", "fn"}, script = "module.add(id, schema, fn);")
    private static native void add(JSObject module, String id, String schema, JSObject fn);
    @JSBody(params = "module", script = "return Object.freeze({byId: Object.freeze(module.byId), describe: module.describe});")
    private static native JSObject finish(JSObject module);
}
