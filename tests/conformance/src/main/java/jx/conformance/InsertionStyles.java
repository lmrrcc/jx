package jx.conformance;

import java.util.Objects;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Browser-only fixture boundary for an explicitly owned stylesheet, never a renderer. */
public final class InsertionStyles {
    public record Rule(int width, String color) {
        public Rule {
            if (width < 1 || width > 256) throw new IllegalArgumentException("Fixture width out of range");
            if (!"rgb(10, 20, 30)".equals(color) && !"rgb(40, 50, 60)".equals(color))
                throw new IllegalArgumentException("Unknown fixture color");
        }
    }

    /** The owner keeps this exact handle until its insertion cleanup. */
    public static final class Sheet {
        private final JSObject node;
        private boolean closed;

        private Sheet(JSObject node) { this.node = Objects.requireNonNull(node); }

        public boolean connected() { return !closed && attached(node); }

        public void close() {
            if (!closed) {
                remove(node);
                closed = true;
            }
        }
    }

    private InsertionStyles() {}

    public static Sheet install(String id, String name, Rule rule) {
        return new Sheet(append(Objects.requireNonNull(id), Objects.requireNonNull(name), rule.width(), rule.color()));
    }

    @JSBody(params = {"id", "name", "width", "color"}, script =
            "var node = document.createElement('style'); node.dataset.insertionOwner = name;"
            + " node.textContent = '#' + CSS.escape(id) + '[data-width=\"' + width + '\"]'"
            + " + '{box-sizing:content-box;width:' + width + 'px;color:' + color + ';}';"
            + " document.head.appendChild(node); return node;")
    private static native JSObject append(String id, String name, int width, String color);

    @JSBody(params = "node", script = "return node.isConnected;")
    private static native boolean attached(JSObject node);

    @JSBody(params = "node", script = "node.remove();")
    private static native void remove(JSObject node);

    @JSBody(params = "id", script = "var node = document.getElementById(id);"
            + " if (!node) throw new Error('Missing insertion target');"
            + " var style = getComputedStyle(node); return style.width + '|' + style.color;")
    public static native String computed(String id);
}
