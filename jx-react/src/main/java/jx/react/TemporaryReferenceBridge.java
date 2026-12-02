package jx.react;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSBodyImport;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** One call owns one inaccessible native React set and response stream. */
final class TemporaryReferenceBridge {
    private TemporaryReferenceBridge() {}
    @JSFunctor interface Released extends JSObject { void run(); }
    static JSObject open(String schema, int capacity, int timeout, Released released) {
        return open(flight(), schema, capacity, timeout, released);
    }
    @JSBody(script = "return Flight;", imports = @JSBodyImport(alias = "Flight", fromModule = "react-server-dom-webpack/client"))
    private static native JSObject flight();
    // TeaVM's fallback for this async body omits import arguments; a parsed getter
    // supplies the actual namespace explicitly instead of relying on that path.
    @JSBody(params = {"Flight", "schema", "capacity", "timeout", "released"}, script = """
        var id = crypto.randomUUID(), nativeSet = Flight.createTemporaryReferenceSet();
        var cancellation = new AbortController(), ended = false, used = false, received = false;
        var reader = null, rejectEnd = null;
        function close(reason) {
          if (ended) return;
          ended = true; clearTimeout(deadline); nativeSet = null;
          var ownedReader = reader, rejectEof = rejectEnd; reader = null; rejectEnd = null;
          cancellation.abort(reason || new Error('Temporary-reference owner disposed'));
          if (rejectEof) rejectEof(cancellation.signal.reason);
          released();
          if (ownedReader) {
            // Native cancel clears pending reads synchronously; do not retain the lock
            // while an underlying cancellation promise is pending or rejects.
            try { Promise.resolve(ownedReader.cancel(cancellation.signal.reason)).catch(function() {}); }
            finally { ownedReader.releaseLock(); }
          }
        }
        var deadline = setTimeout(function() { close(new Error('Temporary-reference deadline exceeded')); }, timeout);
        function requireOpen() { if (ended) throw new Error('Temporary-reference owner is closed'); }
        return Object.freeze({id:id, signal:cancellation.signal, close:function() { close(); },
          encode:async function(values) {
            try {
              requireOpen(); if (used) throw new Error('Temporary-reference request already encoded'); used = true;
              var body = await Flight.encodeReply({owner:id,schema:schema,values:values},
                {temporaryReferences:nativeSet,signal:cancellation.signal});
              requireOpen();
              if (typeof body !== 'string' || new TextEncoder().encode(body).length > 65536)
                throw new Error('Temporary-reference request exceeds its string protocol');
              return body;
            } catch (error) { close(error); throw error; }
          },
          receive:async function(response,decoded) {
            var body = null;
            try {
              requireOpen(); if (!used || received) throw new Error('Temporary-reference response already received'); received = true;
              // Intrinsic Response accessors do not trust a lookalike object or own getters.
              var headers = Object.getOwnPropertyDescriptor(Response.prototype,'headers').get.call(response);
              var status = Object.getOwnPropertyDescriptor(Response.prototype,'status').get.call(response);
              body = Object.getOwnPropertyDescriptor(Response.prototype,'body').get.call(response);
              var get = Headers.prototype.get;
              if (status !== 200 || get.call(headers,'X-JX-Temporary-Owner') !== id ||
                  get.call(headers,'X-JX-Temporary-Schema') !== schema ||
                  get.call(headers,'Content-Type') !== 'text/x-component')
                throw new Error('Temporary-reference response belongs to another exchange');
              if (!body) throw new Error('Temporary-reference response has no stream');
              reader = ReadableStream.prototype.getReader.call(body);
              var resolveEnd, bytes = 0;
              var eof = new Promise(function(resolve,reject) { resolveEnd = resolve; rejectEnd = reject; });
              // Attach immediately so a stream/abort failure cannot become an unhandled rejection.
              eof.catch(function() {});
              var input = new ReadableStream({
                async pull(controller) {
                  try {
                    requireOpen(); var next = await reader.read(); requireOpen();
                    if (next.done) { resolveEnd(); controller.close(); return; }
                    if (!(next.value instanceof Uint8Array) || (bytes += next.value.byteLength) > 65536)
                      throw new Error('Temporary-reference response exceeds byte limit');
                    controller.enqueue(next.value);
                  } catch (error) { controller.error(error); close(error); }
                },
                cancel(reason) { close(reason); }
              });
              var root = Flight.createFromReadableStream(input, {temporaryReferences:nativeSet});
              var checked = Promise.resolve(root).then(function(value) {
              requireOpen();
              var keys = value && typeof value === 'object' ? Reflect.ownKeys(value) : [];
              if (keys.length !== 3 || keys.some(function(key) { return ['owner','schema','values'].indexOf(key) < 0; }))
                throw new Error('Invalid temporary-reference response root');
              function field(name) {
                var item = Object.getOwnPropertyDescriptor(value,name);
                if (!item || !Object.prototype.hasOwnProperty.call(item,'value')) throw new Error('Invalid temporary-reference root accessor');
                return item.value;
              }
              var values = field('values');
              if (field('owner') !== id || field('schema') !== schema || !Array.isArray(values) ||
                  values.length < 1 || values.length > capacity || Reflect.ownKeys(values).length !== values.length + 1)
                throw new Error('Temporary-reference root belongs to another exchange');
              var result = [];
              for (var index = 0; index < values.length; index++) {
                var item = Object.getOwnPropertyDescriptor(values,String(index));
                if (!item || !Object.prototype.hasOwnProperty.call(item,'value')) throw new Error('Invalid temporary-reference result entry');
                result.push(item.value);
              }
              decoded(); requireOpen(); return result;
              });
              var result = (await Promise.all([checked,eof]))[0]; requireOpen();
              clearTimeout(deadline); nativeSet = null; reader.releaseLock(); reader = null; rejectEnd = null;
              return result;
            } catch (error) {
              if (body && !reader) Promise.resolve(body.cancel(error)).catch(function() {});
              close(error); throw error;
            }
          }
        });
        """)
    private static native JSObject open(JSObject flight, String schema, int capacity, int timeout, Released released);
    @JSBody(script = "return function opaqueJavaTemporaryReference() { throw new Error('A Java temporary placeholder cannot be invoked natively'); };")
    static native JSObject token();
    @JSBody(script = "return [];") static native JSObject array();
    @JSBody(params = {"values", "value"}, script = "values.push(value);") static native void append(JSObject values, JSObject value);
    @JSBody(params = {"state", "values"}, script = "return state.encode(values);") static native JSObject encode(JSObject state, JSObject values);
    @JSBody(params = {"state", "response", "decoded"}, script = "return state.receive(response,decoded);")
    static native JSObject receive(JSObject state, JSObject response, Released decoded);
    @JSBody(params = "state", script = "return state.id;") static native String id(JSObject state);
    @JSBody(params = "state", script = "return state.signal;") static native JSObject signal(JSObject state);
    @JSBody(params = "state", script = "state.close();") static native void close(JSObject state);
    @JSBody(params = "value", script = "return value.length;") static native int length(JSObject value);
    @JSBody(params = {"value", "index"}, script = "return value[index];") static native JSObject at(JSObject value, int index);
    @JSBody(params = {"first", "second"}, script = "return first === second;") static native boolean same(JSObject first, JSObject second);
}
