package jx.conformance;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import jx.ExternalStore;

/** Page-owned browser fixture with immutable snapshots and independently owned notifications. */
public final class InteractionStore implements ExternalStore<InteractionStore.Snapshot> {
    public record Snapshot(int value, int revision) {}

    private final String name;
    private final Snapshot initial;
    private Snapshot current;
    private final List<Runnable> readers = new ArrayList<>();
    private final List<Consumer<String>> observers = new ArrayList<>();
    private int readerOpens, readerCloses, observerOpens, observerCloses;

    public InteractionStore(String name, int initialValue) {
        this.name = Objects.requireNonNull(name);
        initial = new Snapshot(initialValue, 0);
        current = initial;
    }

    @Override public Snapshot snapshot() { return current; }
    @Override public Snapshot serverSnapshot() { return initial; }

    @Override public Runnable subscribe(Runnable listener) {
        if (readers.size() >= 8) throw new IllegalStateException("Too many fixture readers");
        readers.add(Objects.requireNonNull(listener));
        readerOpens++;
        return () -> { if (readers.remove(listener)) readerCloses++; };
    }

    public Runnable observe(Consumer<String> observer) {
        if (observers.size() >= 8) throw new IllegalStateException("Too many fixture observers");
        observers.add(Objects.requireNonNull(observer));
        observerOpens++;
        return () -> { if (observers.remove(observer)) observerCloses++; };
    }

    public void increment() {
        current = new Snapshot(current.value() + 1, current.revision() + 1);
        List.copyOf(readers).forEach(Runnable::run);
    }

    public void notifyObservers(String message) {
        for (Consumer<String> observer : List.copyOf(observers)) observer.accept(message);
    }

    public String audit() {
        return name + " " + readers.size() + "/" + observers.size()
                + " opened " + readerOpens + "/" + observerOpens
                + " closed " + readerCloses + "/" + observerCloses;
    }
}
