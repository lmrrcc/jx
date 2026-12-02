package jx.fixture.rsc.client;

import java.util.List;
import java.util.function.Function;
import jx.ClientPropsContract;
import jx.ComponentType;
import jx.View;
import jx.Views;
import jx.WireCodec;
import jx.react.React;
import jx.react.ReactClientReferences;
import org.teavm.jso.JSExceptions;
import org.teavm.jso.JSObject;

/** Fixture-only boundary probe; the real Counter above uses its shared-JAR codec. */
final class ClientPropsProbe {
    private static final IllegalArgumentException FAILURE = new IllegalArgumentException("Original client codec failure");
    private static final ClientPropsContract<String> CONTRACT = new ClientPropsContract<>("probe.nullable", new WireCodec<>() {
        public String schema() { return "nullable-v1"; }
        public String encode(String value) { return value == null ? "N" : "S" + value; }
        public String decode(String value) {
            if (value.equals("throw")) throw FAILURE;
            if (value.equals("N")) return null;
            if (value.startsWith("S")) return value.substring(1);
            throw new IllegalArgumentException("Invalid nullable props");
        }
    });
    private static final ComponentType<String> COMPONENT = new ComponentType<>("NullableClientProps",
            value -> new View.Text(value == null ? "none" : value));
    private static final JSObject MODULE = ReactClientReferences.module(List.of(
            ReactClientReferences.export(CONTRACT, COMPONENT, Function.identity())));
    static JSObject module() { return MODULE; }
    static JSObject element(JSObject reference) {
        return React.element(Views.component(ReactClientReferences.bind(CONTRACT, reference), null));
    }
    static boolean originalFailure(JSObject error) { return JSExceptions.getJavaException(error) == FAILURE; }
}
