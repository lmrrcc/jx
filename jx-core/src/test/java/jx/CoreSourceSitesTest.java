package jx;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import jx.spi.GeneratedSourceSite;
import jx.spi.SourceSite;
import jx.spi.ViewConstruction;
import jx.spi.ViewConstructionRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Core construction contracts, not native source-map or React owner-stack evidence. */
public class CoreSourceSitesTest {
    @TempDir Path directory;

    @Test void sourceIdentityIsBoundedAndMarkerDoesNotRequireRuntimeRetention() throws Exception {
        var site = new SourceSite("sample.Outer$Inner", "__jxSite0");
        assertEquals("sample.Outer$Inner#__jxSite0", site.identity());
        assertEquals(site, new SourceSite("sample.Outer$Inner", "__jxSite0"));
        assertNotEquals(site, new SourceSite("sample.Outer$Inner", "__jxSite1"));
        assertEquals(641, new SourceSite("a".repeat(512), "b".repeat(128)).identity().length());
        assertThrows(NullPointerException.class, () -> new SourceSite(null, "field"));
        assertThrows(NullPointerException.class, () -> new SourceSite("Owner", null));
        for (String owner : List.of("", ".Owner", "Owner.", "a..Owner", "a/Owner", "1Owner", "a".repeat(513)))
            assertThrows(IllegalArgumentException.class, () -> new SourceSite(owner, "field"), owner);
        for (String field : List.of("", "a.b", "a#b", "a-b", "1field", "b".repeat(129)))
            assertThrows(IllegalArgumentException.class, () -> new SourceSite("Owner", field), field);
        assertEquals(RetentionPolicy.CLASS, GeneratedSourceSite.class.getAnnotation(Retention.class).value());
        assertArrayEquals(new ElementType[] {ElementType.FIELD}, GeneratedSourceSite.class.getAnnotation(Target.class).value());
        assertEquals(1, GeneratedSourceSite.class.getMethod("version").getDefaultValue());
    }

    @Test void noProviderAndOldProviderKeepConstructionWithoutInvokingComponents() throws Exception {
        run(NoProvider.class);
        run(OldProviderCompatibility.class, OldProvider.class);
    }

    @Test void onlyTheOuterFactoryReceivesItsSiteAndRawClassInputIsPreserved() throws Exception {
        run(Factories.class, Recording.class);
    }

    @Test void nestedScopesAndAllFailurePathsRestoreThePrecedingScope() throws Exception {
        run(NestedScopes.class, Recording.class);
        run(ProviderFailure.class, Failing.class);
    }

    @Test void providerCannotEnterAConstructionScopeAndTheGuardRecovers() throws Exception {
        run(ReentrantScope.class, Recursive.class);
    }

    @Test void simultaneousScopesDoNotAttributeAnotherThreadOrLeakAfterReturn() throws Exception {
        run(ConcurrentScopes.class, Recording.class);
    }

    private void run(Class<? extends Runnable> fixture, Class<?>... providers) throws Exception {
        Path root = Files.createTempDirectory(directory, "source-sites-");
        Path service = root.resolve("META-INF/services/jx.spi.ViewConstructionRuntime");
        Files.createDirectories(service.getParent());
        Files.writeString(service, Arrays.stream(providers).map(Class::getName).collect(Collectors.joining("\n")));
        var urls = new java.net.URL[] {root.toUri().toURL(),
                View.class.getProtectionDomain().getCodeSource().getLocation(),
                CoreSourceSitesTest.class.getProtectionDomain().getCodeSource().getLocation()};
        try (var loader = new URLClassLoader(urls, ClassLoader.getPlatformClassLoader())) {
            // Only a known test Runnable is instantiated; no application/private core state is inspected.
            loader.loadClass(fixture.getName()).asSubclass(Runnable.class).getConstructor().newInstance().run();
        }
    }

    private record Observation(View view, SourceSite site) {}

    public static class Recording implements ViewConstructionRuntime {
        static final List<Observation> observations = Collections.synchronizedList(new ArrayList<>());
        public boolean supports() { return true; }
        public void created(View view) { observations.add(new Observation(view, null)); }
        public void created(View view, SourceSite site) { observations.add(new Observation(view, site)); }
        public void copied(View copy, View original, boolean refReplaced) { throw new AssertionError("Unexpected copy"); }
    }

    public static final class OldProvider implements ViewConstructionRuntime {
        static final List<View> views = new ArrayList<>();
        public boolean supports() { return true; }
        public void created(View view) { views.add(view); }
        public void copied(View copy, View original, boolean refReplaced) { throw new AssertionError("Unexpected copy"); }
    }

    public static final class Failing extends Recording {
        static final IllegalStateException FAILURE = new IllegalStateException("provider failure");
        static boolean fail = true;
        @Override public void created(View view, SourceSite site) {
            super.created(view, site);
            if (fail) { fail = false; throw FAILURE; }
        }
    }

    public static final class Recursive extends Recording {
        static boolean recurse = true;
        static int supplierCalls;
        @Override public void created(View view, SourceSite site) {
            super.created(view, site);
            if (recurse) {
                recurse = false;
                ViewConstruction.at(site, () -> { supplierCalls++; return view; });
            }
        }
    }

    private static final class Checks {
        static final SourceSite OUTER = new SourceSite("fixture.Owner", "outer");
        static final SourceSite INNER = new SourceSite("fixture.Owner", "inner");
        static void that(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
        static void event(int index, View view, SourceSite site) {
            Observation observed = Recording.observations.get(index);
            that(observed.view() == view, "Not the original completed description at " + index);
            that(java.util.Objects.equals(site, observed.site()), "Wrong construction site at " + index);
        }
        static void failure(Class<? extends Throwable> type, Runnable operation) {
            try { operation.run(); }
            catch (Throwable failure) { if (type.isInstance(failure)) return; throw new AssertionError("Wrong failure", failure); }
            throw new AssertionError("Expected " + type.getSimpleName());
        }
        static void await(CountDownLatch latch) {
            try { that(latch.await(5, TimeUnit.SECONDS), "Concurrent fixture timed out"); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); throw new AssertionError(interrupted); }
        }
    }

    public static final class NoProvider implements Runnable {
        public void run() {
            View output = SourceViews.element(Checks.OUTER, "div", Attributes.create(), "plain");
            Checks.that(output instanceof View.Element element && element.children().equals(List.of(new View.Text("plain"))),
                    "Core requires neither renderer nor source metadata");
            Checks.failure(NullPointerException.class, () -> ViewConstruction.at(null, () -> output));
            Checks.failure(NullPointerException.class, () -> ViewConstruction.at(Checks.OUTER, null));
            Checks.failure(NullPointerException.class, () -> ViewConstruction.at(Checks.OUTER, () -> null));
        }
    }

    public static final class OldProviderCompatibility implements Runnable {
        public void run() {
            AtomicInteger calls = new AtomicInteger();
            var type = new ComponentType<String>("Child", props -> { calls.incrementAndGet(); return null; });
            View output = SourceViews.component(Checks.OUTER, type, "props", "key");
            Checks.that(calls.get() == 0, "Construction invoked the functional component");
            Checks.that(OldProvider.views.size() == 1 && OldProvider.views.getFirst() == output,
                    "Legacy provider default delegation must receive exactly the original view");
        }
    }

    private record Data(int count) {}
    public static final class Peer extends ClassComponent<Data,Data,Void> {
        Peer(Data data) { super(data, data); throw new AssertionError("Class must not be constructed"); }
        public View render() { throw new AssertionError("Class must not render"); }
    }

    public static final class Factories implements Runnable {
        public void run() {
            View child = new View.Text("already-created");
            View parent = SourceViews.element(Checks.OUTER, "section", Attributes.create(), child, "text", List.of("nested"));
            List<Observation> first = List.copyOf(Recording.observations);
            Checks.that(first.getLast().view() == parent && first.getLast().site() == Checks.OUTER,
                    "Outer DOM description did not receive its site");
            Checks.that(first.stream().filter(value -> value.site() != null).count() == 1,
                    "Child normalization acquired the parent's site");
            Checks.that(first.stream().anyMatch(value -> value.view() == child && value.site() == null),
                    "Existing child construction was replaced");
            View fragment = SourceViews.fragment(Checks.INNER, "fragment text");
            Checks.event(Recording.observations.size() - 1, fragment, Checks.INNER);
            Checks.that(Recording.observations.stream().filter(value -> value.site() != null).count() == 2,
                    "Fragment text acquired attribution");

            var field = ClassSchema.field("count", ClassSchema.INTEGER, Data::count);
            var schema = new ClassSchema<Data>(List.of(field), reader -> new Data(reader.get(field)));
            var type = ClassComponentType.normal("Peer", schema, schema, Peer::new, Set.of());
            Data data = new Data(4);
            ClassRef<Peer> ref = new ClassRef<>(value -> {
                if (value instanceof Peer peer) return peer;
                throw new IllegalArgumentException("Not a Peer");
            });
            var direct = (View.ClassComponentView<?,?,?>) SourceViews.component(Checks.OUTER, type, data, "peer", ref);
            Checks.that(direct.props() == data && direct.ref() == ref && direct.component() == type,
                    "Class description lost typed identity");
            ClassProps<Data> input = ClassProps.empty(schema).undefined(field);
            var raw = SourceViews.classPropsView(Checks.INNER, type, input, "raw", ref);
            Checks.that(raw.input() == input && raw.ref() == ref && raw.overrides() == null,
                    "Raw input was resolved or copied before React");
            Checks.event(Recording.observations.size() - 2, direct, Checks.OUTER);
            Checks.event(Recording.observations.size() - 1, raw, Checks.INNER);
            int count = Recording.observations.size();
            Checks.failure(IllegalArgumentException.class,
                    () -> SourceViews.element(Checks.OUTER, "<invalid>", Attributes.create()));
            Checks.that(Recording.observations.size() == count, "Invalid outer view was notified");
        }
    }

    public static final class NestedScopes implements Runnable {
        public void run() {
            var failure = new IllegalArgumentException("supplier failure");
            View outer = ViewConstruction.at(Checks.OUTER, () -> {
                View one = new View.Text("outer-one");
                View inner = ViewConstruction.at(Checks.INNER, () -> new View.Text("inner"));
                Checks.event(0, one, Checks.OUTER); Checks.event(1, inner, Checks.INNER);
                try {
                    ViewConstruction.at(Checks.INNER, () -> { throw failure; });
                    throw new AssertionError("Supplier failure was swallowed");
                }
                catch (IllegalArgumentException caught) { Checks.that(caught == failure, "Supplier failure identity changed"); }
                Checks.failure(NullPointerException.class, () -> ViewConstruction.at(Checks.INNER, () -> null));
                View after = new View.Text("outer-after"); Checks.event(2, after, Checks.OUTER);
                return after;
            });
            Checks.event(2, outer, Checks.OUTER);
            View outside = new View.Text("outside"); Checks.event(3, outside, null);
        }
    }

    public static final class ProviderFailure implements Runnable {
        public void run() {
            try { SourceViews.fragment(Checks.OUTER); throw new AssertionError("Provider did not fail"); }
            catch (IllegalStateException failure) { Checks.that(failure == Failing.FAILURE, "Provider failure was wrapped"); }
            View outside = new View.Text("outside"); Checks.event(1, outside, null);
            View next = SourceViews.fragment(Checks.INNER); Checks.event(2, next, Checks.INNER);
        }
    }

    public static final class ReentrantScope implements Runnable {
        public void run() {
            Checks.failure(IllegalStateException.class, () -> SourceViews.fragment(Checks.OUTER));
            Checks.that(Recursive.supplierCalls == 0, "Reentrant supplier was invoked");
            View outside = new View.Text("outside"); Checks.event(1, outside, null);
            View next = SourceViews.fragment(Checks.INNER); Checks.event(2, next, Checks.INNER);
        }
    }

    public static final class ConcurrentScopes implements Runnable {
        public void run() {
            CountDownLatch entered = new CountDownLatch(2), release = new CountDownLatch(1);
            AtomicReference<Throwable> failed = new AtomicReference<>();
            Thread first = worker("a", Checks.OUTER, entered, release, failed);
            Thread second = worker("b", Checks.INNER, entered, release, failed);
            first.start(); second.start();
            try {
                Checks.await(entered);
                new View.Text("main");
            } finally {
                release.countDown();
                try { join(first); }
                finally { join(second); }
            }
            if (failed.get() != null) throw new AssertionError("Worker failed", failed.get());
            Checks.that(Recording.observations.size() == 5, "Lost or duplicate notification");
            for (Observation event : Recording.observations) {
                String label = ((View.Text) event.view()).value();
                SourceSite expected = label.equals("a") ? Checks.OUTER : label.equals("b") ? Checks.INNER : null;
                Checks.that(java.util.Objects.equals(expected, event.site()), "Attribution crossed threads or survived return: " + label);
            }
        }
        private static Thread worker(String label, SourceSite site, CountDownLatch entered,
                CountDownLatch release, AtomicReference<Throwable> failed) {
            return new Thread(() -> {
                try {
                    ViewConstruction.at(site, () -> { entered.countDown(); Checks.await(release); return new View.Text(label); });
                    new View.Text("after-" + label);
                } catch (Throwable failure) { failed.compareAndSet(null, failure); }
            }, "source-site-" + label);
        }
        private static void join(Thread worker) {
            try {
                worker.join(5_000);
                if (worker.isAlive()) { worker.interrupt(); worker.join(5_000); throw new AssertionError("Worker did not terminate"); }
            } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); throw new AssertionError(interrupted); }
        }
    }
}
