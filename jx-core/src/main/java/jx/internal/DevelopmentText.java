package jx.internal;

import java.util.Objects;
import jx.View;

/** Compiler-to-renderer development descriptor. Not an application authoring API.
 * Immutable text, never HTML. The development React bridge may replace its value
 * by source-slot id within the same compiled generation. Outside a development
 * session the fallback is rendered. No application state or effects are owned here. */
public record DevelopmentText(String id, String fallback) implements View.Extension {
    public DevelopmentText { Objects.requireNonNull(id); Objects.requireNonNull(fallback); }
}
