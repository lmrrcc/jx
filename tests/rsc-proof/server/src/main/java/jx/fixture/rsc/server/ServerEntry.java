package jx.fixture.rsc.server;

import jx.Views;
import jx.ComponentType;
import jx.Promise;
import jx.fixture.rsc.CounterProps;
import jx.fixture.rsc.CounterPropsReferences;
import jx.fixture.rsc.DeferredProps;
import jx.fixture.rsc.DeferredPropsReferences;
import jx.fixture.rsc.FileProps;
import jx.fixture.rsc.FilePropsReferences;
import java.time.Instant;
import jx.fixture.rsc.DateProps;
import jx.fixture.rsc.DatePropsReferences;
import jx.fixture.rsc.DateHandleProps;
import jx.fixture.rsc.DateHandlePropsReferences;
import jx.fixture.rsc.BigIntegerProps;
import jx.fixture.rsc.BigIntegerPropsReferences;
import jx.fixture.rsc.BigIntegerValues;
import jx.BinaryValue;
import jx.fixture.rsc.BinaryProps;
import jx.fixture.rsc.BinaryPropsReferences;
import jx.fixture.rsc.BinaryKindsProps;
import jx.fixture.rsc.BinaryKindsPropsReferences;
import jx.react.React;
import jx.react.ReactServerComponents;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Framework-owned host boundary; the component itself is ordinary Java/JX. */
public final class ServerEntry {
    private ServerEntry() {}
    @JSFunctor interface Render extends JSObject { JSObject render(String request, JSObject counter, JSObject data); }
    @JSFunctor interface CacheRender extends JSObject { JSObject render(JSObject data, Action ready); }
    @JSFunctor interface Snapshot extends JSObject { JSObject get(); }
    @JSFunctor interface Action extends JSObject { void run(); }
    @JSFunctor interface Outside extends JSObject { boolean check(); }
    @JSFunctor interface AsyncContext extends JSObject { JSObject render(String mode, JSObject data, Action ready); }
    @JSFunctor interface AsyncShared extends JSObject { JSObject create(JSObject data); }
    @JSFunctor interface Note extends JSObject { void accept(String event); }
    @JSFunctor interface ObserverError extends JSObject { JSObject create(Note note); }
    @JSFunctor interface StreamRender extends JSObject { JSObject render(String label, JSObject client, JSObject source, Action release); }
    @JSFunctor interface DateRender extends JSObject { JSObject render(String label, JSObject client, String mode); }
    public static void main(String[] arguments) {
        register((request, counter, data) -> {
            ComponentType<CounterProps> component = counter == null ? null : CounterPropsReferences.bindCONTRACT(counter);
            Promise<String> result = data == null ? null : React.promise(data).map(ServerEntry::text);
            return ReactServerComponents.element(Views.component(ServerPage.JX, new ServerPage.Props(request, component, result)));
        }, (data, ready) -> {
            var audit = new CacheProbe.Audit(ready::run);
            var props = new CacheProbe.Props(audit, React.promise(data).map(ServerEntry::text));
            return cacheHandle(ReactServerComponents.element(Views.component(CacheProbe.JX, props)),
                    audit::snapshot, audit::lateListener, audit::close);
        }, CacheProbe::outside, (mode, data, ready) -> {
            var request = new AsyncContextProbe.Request(AsyncContextProbe.Mode.valueOf(mode),
                    React.promise(data).map(ServerEntry::text), ready::run);
            return ReactServerComponents.element(Views.component(AsyncContextProbe.JX, new AsyncContextProbe.Props(request)));
        }, AsyncContextProbe::shared, note -> ObserverErrorProbe.create(note::accept));
        registerPromise((request, component, data) -> ReactServerComponents.element(Views.component(
                DeferredPropsReferences.bindCONTRACT(component), new DeferredProps(request,
                        React.promise(data).map(ServerEntry::message)))));
        registerStream((label, client, source, release) -> {
            var owned = new StreamRequest(React.promise(source).map(ServerEntry::message), release::run);
            try {
                var props = new CancellablePage.Props(label, DeferredPropsReferences.bindCONTRACT(client), owned);
                return streamHandle(ReactServerComponents.element(Views.component(CancellablePage.JX, props)),
                        owned::close, owned::snapshot);
            } catch (RuntimeException | Error failure) { owned.close(); throw failure; }
        });
        registerFile((label, client, source) -> ReactServerComponents.element(Views.component(
                FilePropsReferences.bindCONTRACT(client), new FileProps(label, React.file(source)))));
        registerDate((label, client, mode) -> {
            long milliseconds = switch (mode) {
                case "epoch" -> 0;
                case "before" -> -1;
                case "max" -> 8_640_000_000_000_000L;
                case "min" -> -8_640_000_000_000_000L;
                default -> throw new IllegalArgumentException("Unknown date fixture mode");
            };
            return ReactServerComponents.element(Views.component(DatePropsReferences.bindCONTRACT(client),
                    new DateProps(label, Instant.ofEpochMilli(milliseconds))));
        });
        registerDates((label, client, mode) -> ReactServerComponents.element(Views.component(
                DateHandlePropsReferences.bindCONTRACT(client), new DateHandleProps(label,
                    mode.equals("invalid") ? React.invalidDate() : React.date(Instant.EPOCH),
                    React.date(Instant.EPOCH)))));
        registerInteger((label, client, mode) -> ReactServerComponents.element(Views.component(
                BigIntegerPropsReferences.bindCONTRACT(client),new BigIntegerProps(label,BigIntegerValues.value(mode)))));
        registerBinary((label,client,unused)->{
            byte[] bytes={(byte)255,(byte)128,65};
            BinaryValue first=React.binary(BinaryValue.Kind.UINT8_ARRAY,bytes);
            BinaryValue other=React.binary(BinaryValue.Kind.UINT8_ARRAY,bytes);
            bytes[0]=0;
            return ReactServerComponents.element(Views.component(BinaryPropsReferences.bindCONTRACT(client),
                    new BinaryProps(label,first,first,other,React.binary(BinaryValue.Kind.ARRAY_BUFFER,
                            new byte[]{0,(byte)255,(byte)128,65,90,7}))));
        });
        registerBinaryKinds((label,client,unused)->{
            var values=new java.util.ArrayList<BinaryValue>();
            for(var kind:BinaryKindsProps.KINDS){
                byte[] bytes=BinaryKindsProps.bytes(kind);
                values.add(React.binary(kind,bytes));bytes[0]=0;
            }
            return ReactServerComponents.element(Views.component(BinaryKindsPropsReferences.bindCONTRACT(client),
                    new BinaryKindsProps(label,values,values)));
        });
    }
    @JSBody(params = {"render", "cache", "outside", "asyncContext", "asyncShared", "observerError"}, script = "globalThis.__jxRscProof = {render, cache, outside, asyncContext, asyncShared, observerError};")
    private static native void register(Render render, CacheRender cache, Outside outside, AsyncContext asyncContext,
            AsyncShared asyncShared, ObserverError observerError);
    @JSBody(params = {"element", "snapshot", "late", "close"}, script = "return {element, snapshot, late, close};")
    private static native JSObject cacheHandle(JSObject element, Snapshot snapshot, Action late, Action close);
    @JSBody(params = "value", script = "if (typeof value !== 'string' || !/^[a-z]{1,32}$/.test(value)) throw new Error('Invalid proof data'); return value;")
    private static native String text(JSObject value);
    @JSBody(params = "value", script = "if (value === null) return null; if (typeof value !== 'string' || value.length > 65535) throw new Error('Invalid proof message'); return value;")
    private static native String message(JSObject value);
    @JSBody(params = "render", script = "globalThis.__jxRscProof.promise = render;")
    private static native void registerPromise(Render render);
    @JSBody(params = "render", script = "globalThis.__jxRscProof.stream = render;")
    private static native void registerStream(StreamRender render);
    @JSBody(params = {"element", "close", "snapshot"}, script = "return {element, close, snapshot};")
    private static native JSObject streamHandle(JSObject element, Action close, Snapshot snapshot);
    @JSBody(params = "render", script = "globalThis.__jxRscProof.file = render;")
    private static native void registerFile(Render render);
    @JSBody(params = "render", script = "globalThis.__jxRscProof.date = render;")
    private static native void registerDate(DateRender render);
    @JSBody(params = "render", script = "globalThis.__jxRscProof.dates = render;")
    private static native void registerDates(DateRender render);
    @JSBody(params = "render", script = "globalThis.__jxRscProof.integer = render;")
    private static native void registerInteger(DateRender render);
    @JSBody(params = "render", script = "globalThis.__jxRscProof.binary = render;")
    private static native void registerBinary(Render render);
    @JSBody(params = "render", script = "globalThis.__jxRscProof.binaryKinds = render;")
    private static native void registerBinaryKinds(Render render);
}
