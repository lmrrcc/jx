package jx.fixture.rsc.client;

import java.util.List;
import jx.Promise;
import jx.react.React;
import jx.react.ReactTemporaryReferences;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Framework proof host adapter, not application business logic or an authorized action host. */
final class TemporaryTransport {
    private TemporaryTransport() {}
    static <T> Promise<List<T>> forward(ReactTemporaryReferences<T> owner,
            List<ReactTemporaryReferences.Reference<T>> references, String mode, Runnable decoded) {
        Promise<List<T>> result = owner.encode(references).flatMap(body ->
                React.promise(send(owner.requestId(),owner.schema(),body,owner.signal(),mode)).flatMap(response -> owner.receive(response,decoded)));
        result.whenSettled(ignored -> {}, failure -> owner.close());
        return result;
    }
    @JSBody(params={"owner","schema","body","signal","mode"},script="""
        return fetch('/temporary?mode='+encodeURIComponent(mode),{
          method:'POST',credentials:'omit',redirect:'error',cache:'no-store',signal:signal,
          headers:{'Content-Type':'text/plain;charset=UTF-8','X-JX-Temporary-Owner':owner,'X-JX-Temporary-Schema':schema},body:body
        });
        """) private static native JSObject send(String owner,String schema,JSObject body,JSObject signal,String mode);
}
