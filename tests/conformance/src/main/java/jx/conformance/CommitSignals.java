package jx.conformance;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Page-owned, bounded command source for observing a stable layout subscription. */
public final class CommitSignals {
    private final String name;
    private final List<Runnable> listeners = new ArrayList<>();
    private int opened, closed;

    public CommitSignals(String name) { this.name = Objects.requireNonNull(name); }

    public Runnable subscribe(Runnable listener) {
        if (listeners.size() >= 8) throw new IllegalStateException("Too many layout listeners");
        listeners.add(Objects.requireNonNull(listener)); opened++;
        return () -> { if (listeners.remove(listener)) closed++; };
    }

    public void emit() { List.copyOf(listeners).forEach(Runnable::run); }

    public String audit() { return name + " " + listeners.size() + " opened " + opened + " closed " + closed; }
}
