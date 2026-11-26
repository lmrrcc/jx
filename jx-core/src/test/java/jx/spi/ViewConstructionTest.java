package jx.spi;

import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Collectors;
import jx.View;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Each case gets a fresh core class loader and a test-owned services file. No provider
 * registration is placed in production or on the ordinary test class path. */
class ViewConstructionTest {
    @TempDir Path directory;

    @Test void absenceAndUnsupportedProvidersPreserveOrdinaryCoreConstruction() throws Exception {
        run(ViewConstructionFixture.NoProvider.class);
        run(ViewConstructionFixture.NoProvider.class, ViewConstructionFixture.Inactive.class);
    }

    @Test void everyCoreRecordIsValidatedAndFullyAssignedBeforeNotification() throws Exception {
        run(ViewConstructionFixture.AllRecords.class, ViewConstructionFixture.Recording.class);
    }

    @Test void copyingRetainsOriginalIdentityAndExplicitRefOverrideIntent() throws Exception {
        run(ViewConstructionFixture.Copies.class, ViewConstructionFixture.Recording.class);
    }

    @Test void providerFailureAndReentrancyNeverSilentlyDropMetadataAndGuardRecovers() throws Exception {
        run(ViewConstructionFixture.CallbackFailure.class, ViewConstructionFixture.Failing.class);
        run(ViewConstructionFixture.RecursiveCallback.class, ViewConstructionFixture.Recursive.class);
    }

    @Test void ambiguousUnboundedAndRecursiveDiscoveryRemainExplicitFailures() throws Exception {
        run(ViewConstructionFixture.DiscoveryFailure.class,
                ViewConstructionFixture.Recording.class, ViewConstructionFixture.SecondActive.class);
        run(ViewConstructionFixture.DiscoveryFailure.class, ViewConstructionFixture.RecursiveSupports.class);
        run(ViewConstructionFixture.ConstructorFailure.class, ViewConstructionFixture.RecursiveConstructor.class);
        run(ViewConstructionFixture.DiscoveryFailure.class,
                ViewConstructionFixture.P01.class, ViewConstructionFixture.P02.class,
                ViewConstructionFixture.P03.class, ViewConstructionFixture.P04.class,
                ViewConstructionFixture.P05.class, ViewConstructionFixture.P06.class,
                ViewConstructionFixture.P07.class, ViewConstructionFixture.P08.class,
                ViewConstructionFixture.P09.class, ViewConstructionFixture.P10.class,
                ViewConstructionFixture.P11.class, ViewConstructionFixture.P12.class,
                ViewConstructionFixture.P13.class, ViewConstructionFixture.P14.class,
                ViewConstructionFixture.P15.class, ViewConstructionFixture.P16.class,
                ViewConstructionFixture.P17.class);
    }

    @Test void callbackGuardIsPerThreadAndCallbacksDoNotHoldDiscoveryLock() throws Exception {
        run(ViewConstructionFixture.ConcurrentCalls.class, ViewConstructionFixture.Concurrent.class);
    }

    private void run(Class<? extends Runnable> fixture, Class<?>... providers) throws Exception {
        Path root = Files.createTempDirectory(directory, "services-");
        Path services = root.resolve("META-INF/services/jx.spi.ViewConstructionRuntime");
        Files.createDirectories(services.getParent());
        Files.writeString(services, Arrays.stream(providers).map(Class::getName).collect(Collectors.joining("\n")));
        var urls = new java.net.URL[] { root.toUri().toURL(),
                View.class.getProtectionDomain().getCodeSource().getLocation(),
                ViewConstructionFixture.class.getProtectionDomain().getCodeSource().getLocation() };
        try (var loader = new URLClassLoader(urls, ClassLoader.getPlatformClassLoader())) {
            // Only this test's known Runnable fixture is instantiated. Application classes
            // and private implementation state are never inspected through reflection.
            // The unchanged test runner TCCL deliberately cannot see these providers:
            // discovery must use the loader owning core, not the first caller's TCCL.
            loader.loadClass(fixture.getName()).asSubclass(Runnable.class).getConstructor().newInstance().run();
        }
    }
}
