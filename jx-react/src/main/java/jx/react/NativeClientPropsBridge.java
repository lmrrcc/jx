package jx.react;

import java.util.ArrayList;
import java.util.Objects;
import jx.NativeClientPropsContract;
import jx.NativeClientPropsContract.Child;
import jx.NativeClientPropsContract.FunctionSlot;
import jx.NativeClientPropsContract.FormSlot;
import jx.NativeClientPropsContract.PromiseSlot;
import jx.NativeClientPropsContract.FileSlot;
import jx.NativeClientPropsContract.DateSlot;
import jx.NativeClientPropsContract.DateHandleSlot;
import jx.NativeClientPropsContract.BigIntegerSlot;
import jx.NativeClientPropsContract.BinarySlot;
import jx.BinaryValue;
import jx.DateValue;
import java.time.Instant;
import java.math.BigInteger;
import jx.FormData;
import jx.Promise;
import jx.ServerFunction;
import jx.ServerFormAction;
import jx.View;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSBodyImport;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSFunctor;

/** Explicit native-slot envelope; no raw Java maps, reflection or native React internals. */
final class NativeClientPropsBridge {
    private NativeClientPropsBridge() {}
    private static final JSObject ENCODED_PROMISES = weakMap(), DECODED_PROMISES = weakMap();

    static <P,D> JSObject encode(NativeClientPropsContract<P,D> contract, P props) {
        String payload = contract.encodeData(props);
        JSObject slots = array();
        for (int i = 0; i < contract.slots().size(); i++) {
            var slot = contract.slots().get(i);
            JSObject value = switch (slot) {
                case Child<P> child -> React.element(child.value().apply(props));
                case FunctionSlot<P,?,?> function -> function(function, props);
                case FormSlot<P,?> form -> form(form, props);
                case PromiseSlot<P,?> promise -> promise(promise, props);
                case FileSlot<P> file -> BrowserFiles.encode(file.value().apply(props), file.maxBytes());
                case DateSlot<P> date -> BrowserDates.encode(date, date.value().apply(props));
                case DateHandleSlot<P> date -> BrowserDates.encode(date.value().apply(props));
                case BigIntegerSlot<P> integer -> BrowserBigIntegers.encode(integer, integer.value().apply(props));
                case BinarySlot<P> binary -> BrowserBinaries.encode(binary.value().apply(props), binary.kind(), binary.maxBytes());
            };
            var metadata = contract.layout().get(i);
            append(slots, metadata.name(), metadata.kind().name(), metadata.id(), metadata.input(), metadata.output(), value);
        }
        return envelope(contract.id(), contract.schema(), contract.dataSchema(), payload, slots);
    }
    private static <P,I,O> JSObject function(FunctionSlot<P,I,O> slot, P props) {
        var handle = Objects.requireNonNull(slot.value().apply(props), "Native server function slot");
        if (handle.contract() != slot.contract()) throw new IllegalArgumentException("Server function slot belongs to another contract");
        return ServerFunctionBridge.reference(handle);
    }
    private static <P,S> JSObject form(FormSlot<P,S> slot, P props) {
        var handle = Objects.requireNonNull(slot.value().apply(props), "Native server form slot");
        if (handle.contract() != slot.contract()) throw new IllegalArgumentException("Server form slot belongs to another contract");
        return ServerFunctionBridge.reference(handle);
    }
    private static <P,T> JSObject promise(PromiseSlot<P,T> slot, P props) {
        Promise<T> source = Objects.requireNonNull(slot.value().apply(props), "Native promise slot");
        // The ordinary Java thenable deliberately preserves Java object identity.
        // Flight instead needs the codec's native string, never a TeaVM String peer.
        return encoded(ENCODED_PROMISES, slot, source,
                () -> React.thenable(source.map(value -> Interop.text(slot.encodeValue(value)))));
    }
    private static <P,T> Promise<T> promise(PromiseSlot<P,T> slot, JSObject source) {
        // The weak identity pair is a declared slot and its native promise, never payload
        // metadata. Only this slot's typed factory inserts the opaque Java Promise<T>.
        // Reuse the same confined erased JSO boundary as React's typed hook storage.
        return Interop.value(decoded(DECODED_PROMISES, slot, source,
                () -> React.promise(source).map(value -> slot.decodeValue(promiseText(value)))));
    }
    static <P,D> P decode(NativeClientPropsContract<P,D> contract, JSObject envelope) {
        contract.validate();
        JSObject expected = array();
        for (var metadata : contract.layout())
            append(expected, metadata.name(), metadata.kind().name(), metadata.id(), metadata.input(), metadata.output(), null);
        JSObject checked = validate(envelope, contract.id(), contract.schema(), contract.dataSchema(), expected, BrowserBinaries.inspector());
        return contract.decode(payload(checked), new NativeClientPropsContract.Reader<>() {
            @Override public View get(Child<P> field) { return child(value(checked, contract.index(field))); }
            @Override public <I,O> ServerFunction<I,O> get(FunctionSlot<P,I,O> field) {
                return ReactServerFunctions.bind(field.contract(), value(checked, contract.index(field)));
            }
            @Override public <S> ServerFormAction<S> get(FormSlot<P,S> field) {
                return ReactServerFunctions.bindForm(field.contract(), value(checked, contract.index(field)));
            }
            @Override public <T> Promise<T> get(PromiseSlot<P,T> field) {
                return promise(field, value(checked, contract.index(field)));
            }
            @Override public FormData.File get(FileSlot<P> field) {
                return BrowserFiles.decode(value(checked, contract.index(field)), field.maxBytes());
            }
            @Override public Instant get(DateSlot<P> field) {
                return BrowserDates.decode(field, value(checked, contract.index(field)));
            }
            @Override public DateValue get(DateHandleSlot<P> field) {
                return BrowserDates.decodeHandle(value(checked, contract.index(field)));
            }
            @Override public BigInteger get(BigIntegerSlot<P> field) {
                return BrowserBigIntegers.decode(field, value(checked, contract.index(field)));
            }
            @Override public BinaryValue get(BinarySlot<P> field) {
                return BrowserBinaries.decode(value(checked, contract.index(field)), field.kind(), field.maxBytes());
            }
        });
    }
    @JSFunctor interface NativePromise extends JSObject { JSObject create(); }
    @JSFunctor interface JavaPromise extends JSObject { Object create(); }
    @JSBody(script = "return new WeakMap();") private static native JSObject weakMap();
    @JSBody(params = {"scopes", "slot", "source", "create"}, script = "var cache = scopes.get(slot); if (!cache) { cache = new WeakMap(); scopes.set(slot,cache); } var value = cache.get(source); if (!value) { value = create(); cache.set(source,value); } return value;")
    private static native JSObject encoded(JSObject scopes, Object slot, Object source, NativePromise create);
    @JSBody(params = {"scopes", "slot", "source", "create"}, script = "var cache = scopes.get(slot); if (!cache) { cache = new WeakMap(); scopes.set(slot,cache); } var value = cache.get(source); if (!value) { value = create(); cache.set(source,value); } return value;")
    private static native Object decoded(JSObject scopes, Object slot, JSObject source, JavaPromise create);
    @JSBody(params = "value", script = "if (typeof value !== 'string' || value.length > 65536) throw new TypeError('Native promise result must be a bounded string'); return value;")
    private static native String promiseText(JSObject value);
    private static View child(JSObject nativeValue) {
        return switch (nodeKind(nativeValue)) {
            case 0 -> null;
            case 4 -> View.Empty.INSTANCE;
            case 1 -> new View.Text(nodeText(nativeValue));
            case 2 -> React.borrowedElement(nativeValue);
            case 5 -> React.borrowedChild(nativeValue);
            case 3 -> {
                var children = new ArrayList<View>();
                for (int i = 0; i < length(nativeValue); i++) {
                    View value = child(at(nativeValue, i));
                    children.add(value == null ? View.Empty.INSTANCE : value);
                }
                yield new View.Items(children);
            }
            default -> throw new IllegalArgumentException("Invalid native child slot");
        };
    }
    @JSBody(script = "return [];") private static native JSObject array();
    @JSBody(params = {"slots", "name", "kind", "id", "input", "output", "value"},
            script = "slots.push({name:name, kind:kind, id:id, input:input, output:output, value:value});")
    private static native void append(JSObject slots, String name, String kind, String id, String input, String output, JSObject value);
    @JSBody(params = {"id", "schema", "dataSchema", "payload", "slots"},
            script = "return {__jxClient:id, __jxSchema:schema, __jxDataSchema:dataSchema, __jxProps:payload, __jxSlots:slots};")
    private static native JSObject envelope(String id, String schema, String dataSchema, String payload, JSObject slots);
    @JSBody(params = {"props", "id", "schema", "dataSchema", "expected", "binaryInspector"}, script = """
        function fields(object, names) {
          if (object === null || typeof object !== 'object' || Array.isArray(object)) throw new TypeError('Invalid native props envelope');
          var keys = Reflect.ownKeys(object);
          if (keys.length !== names.length || keys.some(function(key) { return names.indexOf(key) < 0; })) throw new TypeError('Unexpected native props field');
          var result = Object.create(null);
          names.forEach(function(name) {
            var field = Object.getOwnPropertyDescriptor(object, name);
            if (!field || !Object.prototype.hasOwnProperty.call(field, 'value')) throw new TypeError('Native props accessors are not supported');
            result[name] = field.value;
          });
          return result;
        }
        function text(value, expected) {
          if (typeof value !== 'string' || value.length > 128 || value !== expected) throw new TypeError('Native props contract differs');
        }
        var copy = fields(props, ['__jxClient','__jxSchema','__jxDataSchema','__jxProps','__jxSlots']);
        text(copy.__jxClient,id); text(copy.__jxSchema,schema); text(copy.__jxDataSchema,dataSchema);
        if (typeof copy.__jxProps !== 'string' || copy.__jxProps.length > 65536) throw new TypeError('Native props data exceeds limit');
        var slots = copy.__jxSlots;
        if (!Array.isArray(slots) || slots.length !== expected.length || slots.length > 32 || Reflect.ownKeys(slots).length !== slots.length + 1)
          throw new TypeError('Native props slot layout differs');
        var remaining = 4096, textRemaining = 1048576;
        function node(value, depth) {
          if (--remaining < 0 || depth > 64) throw new TypeError('Native child collection exceeds limit');
          if (typeof value === 'string' && (textRemaining -= value.length) < 0) throw new TypeError('Native child text exceeds limit');
          if (value === null || typeof value === 'boolean' || typeof value === 'string' || typeof value === 'number' || React.isValidElement(value)) return value;
          // Flight may return a deferred opaque node even when the completed
          // value is an element. React must resolve/validate it where rendered,
          // inside the application's Suspense/error boundary, never here.
          if (!Array.isArray(value)) {
            if (typeof value === 'object') return value;
            throw new TypeError('Invalid native child slot');
          }
          if (value.length > remaining) throw new TypeError('Native child collection exceeds limit');
          if (Reflect.ownKeys(value).length !== value.length + 1) throw new TypeError('Invalid native child slot');
          var copy = [];
          for (var j = 0; j < value.length; j++) {
            var entry = Object.getOwnPropertyDescriptor(value,String(j));
            if (!entry || !Object.prototype.hasOwnProperty.call(entry,'value')) throw new TypeError('Invalid native child entry');
            copy.push(node(entry.value,depth + 1));
          }
          return Object.freeze(copy);
        }
        var values = [];
        for (var i = 0; i < slots.length; i++) {
          var entry = Object.getOwnPropertyDescriptor(slots,String(i));
          if (!entry || !Object.prototype.hasOwnProperty.call(entry,'value')) throw new TypeError('Invalid native slot entry');
          var slot = fields(entry.value,['name','kind','id','input','output','value']);
          ['name','kind','id','input','output'].forEach(function(key) { text(slot[key],expected[i][key]); });
          if (slot.kind === 'CHILD') slot.value = node(slot.value,0);
          else if (slot.kind === 'PROMISE') {
            if (slot.value === null || typeof slot.value !== 'object') throw new TypeError('Invalid native promise slot');
            var owner = slot.value, then;
            for (var depth = 0; owner !== null && depth < 8; depth++, owner = Object.getPrototypeOf(owner)) {
              var field = Object.getOwnPropertyDescriptor(owner,'then');
              if (field) { then = field; break; }
            }
            if (!then || !Object.prototype.hasOwnProperty.call(then,'value') || typeof then.value !== 'function')
              throw new TypeError('Invalid native promise slot');
          }
          else if (slot.kind === 'FILE') {
            var file = fields(slot.value,['blob','name','modified']);
            var limit = Number(slot.input), size, type;
            try {
              size = Object.getOwnPropertyDescriptor(Blob.prototype,'size').get.call(file.blob);
              type = Object.getOwnPropertyDescriptor(Blob.prototype,'type').get.call(file.blob);
            } catch (_) { throw new TypeError('Native file slot requires a Blob'); }
            if (!Number.isSafeInteger(size) || size < 0 || size > limit ||
                typeof file.name !== 'string' || file.name.length > 1024 || type.length > 256 ||
                !Number.isSafeInteger(file.modified)) throw new TypeError('Native file metadata or size exceeds its contract');
          }
          else if (slot.kind === 'DATE_HANDLE') {
            var date = fields(slot.value,['date']).date;
            if (date !== null) {
              try { Date.prototype.getTime.call(date); }
              catch (_) { throw new TypeError('Native Date handle requires a Date or encoded invalid value'); }
            }
          }
          else if (slot.kind === 'DATE') {
            var millis;
            try { millis = Date.prototype.getTime.call(slot.value); }
            catch (_) { throw new TypeError('Native Date slot requires a Date'); }
            if (!Number.isSafeInteger(millis) || Math.abs(millis) > 8640000000000000)
              throw new TypeError('Invalid native Date instant');
          }
          else if (slot.kind === 'BIG_INTEGER') {
            if (typeof slot.value !== 'bigint') throw new TypeError('Invalid native BigInt');
            var bound = BigInt(1) << BigInt(slot.input);
            if (slot.value <= -bound || slot.value >= bound)
              throw new RangeError('Native BigInt exceeds magnitude bit limit');
          }
          else if (slot.kind === 'BINARY') binaryInspector(slot.value,slot.output,Number(slot.input));
          else if (typeof slot.value !== 'function') throw new TypeError('Invalid native server reference');
          values.push(slot.value);
        }
        return {payload:copy.__jxProps, values:values};
        """, imports = @JSBodyImport(alias = "React", fromModule = "react"))
    private static native JSObject validate(JSObject props, String id, String schema, String dataSchema, JSObject expected, JSObject binaryInspector);
    @JSBody(params = "checked", script = "return checked.payload;") private static native String payload(JSObject checked);
    @JSBody(params = {"checked", "index"}, script = "return checked.values[index];") private static native JSObject value(JSObject checked, int index);
    @JSBody(params = "value", script = "return value === null ? 0 : typeof value === 'boolean' ? 4 : typeof value === 'string' || typeof value === 'number' ? 1 : React.isValidElement(value) ? 2 : Array.isArray(value) ? 3 : typeof value === 'object' ? 5 : -1;",
            imports = @JSBodyImport(alias = "React", fromModule = "react")) private static native int nodeKind(JSObject value);
    @JSBody(params = "value", script = "return String(value);") private static native String nodeText(JSObject value);
    @JSBody(params = "value", script = "return value.length;") private static native int length(JSObject value);
    @JSBody(params = {"value", "index"}, script = "return value[index];") private static native JSObject at(JSObject value, int index);
}
