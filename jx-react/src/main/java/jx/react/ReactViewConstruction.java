package jx.react;

import jx.View;
import jx.spi.ViewConstructionRuntime;
import jx.spi.SourceSite;
import org.teavm.interop.PlatformMarker;
import org.teavm.interop.Platforms;

/** Service provider for the JavaScript React adapter. Discovery on the JVM is
 * inert: no React native method or application component is initialized. */
public final class ReactViewConstruction implements ViewConstructionRuntime {
    public ReactViewConstruction() {}

    @Override public boolean supports() { return javascript(); }
    @PlatformMarker(Platforms.JAVASCRIPT)
    private static boolean javascript() { return false; }

    @Override public void created(View value) {
        requireJavaScript();
        ReactCreations.created(value);
    }
    @Override public void copied(View copy, View original, boolean refReplaced) {
        requireJavaScript();
        ReactCreations.copied(copy, original, refReplaced);
    }
    @Override public void created(View value, SourceSite site) {
        requireJavaScript();
        ReactCreations.created(value, site);
    }
    private static void requireJavaScript() {
        if (!javascript()) throw new UnsupportedOperationException("React View construction requires JavaScript");
    }
}
