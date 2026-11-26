package jx.react;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSString;

/** Framework-only browser probe of failed native construction; not an application API.
 * An invalid native container deliberately reaches React through the package-private
 * instruction builder. Production callers still supply renderer-owned DomElement values. */
public final class PortalRetentionProbe {
    private PortalRetentionProbe() {}

    public static String verify() {
        NativeTree.PortalSlot slot = new NativeTree.PortalSlot();
        NativeTree failed = new NativeTree();
        JSObject attempt = failed.finish(failed.portal(failed.value(JSString.valueOf("probe")), invalidTarget(), slot));
        String failure = failure(NativeTree.MATERIALIZE, attempt);
        if (!"Target container is not a DOM element.".equals(failure))
            throw new IllegalStateException("Expected React's container error, received: " + failure);
        if (slot.value() != null) throw new IllegalStateException("A failed portal construction published a value");

        NativeTree retry = new NativeTree();
        JSObject result = NativeTree.materialize(retry.finish(retry.portal(
                retry.value(JSString.valueOf("probe")), body(), slot)));
        if (result == null || !same(result, slot.value()))
            throw new IllegalStateException("The successful retry did not retain its exact native portal");
        return "failed once;empty=true;retry=retained";
    }

    @JSBody(script = "return {};") private static native JSObject invalidTarget();
    @JSBody(script = "return document.body;") private static native JSObject body();
    @JSBody(params = {"left", "right"}, script = "return left === right;")
    private static native boolean same(JSObject left, JSObject right);
    @JSBody(params = {"materialize", "plan"}, script = "try { materialize(plan); return ''; } catch (error) { return String(error.message); }")
    private static native String failure(JSObject materialize, JSObject plan);
}
