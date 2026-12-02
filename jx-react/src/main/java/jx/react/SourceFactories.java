package jx.react;

import jx.spi.SourceSite;
import org.teavm.backend.javascript.spi.GeneratedBy;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** One immutable native factory table per TeaVM generation, with no application objects. */
final class SourceFactories {
    private static final JSObject FACTORIES = factories();
    private SourceFactories() {}

    static JSObject get(SourceSite site) { return lookup(FACTORIES, site.identity()); }

    @GeneratedBy(SourceFactoriesGenerator.class)
    private static native JSObject factories();

    @JSBody(params = {"factories", "identity"}, script = """
        var factory = factories[identity];
        if (typeof factory !== 'function') throw new Error('Missing compiled JX source site: ' + identity);
        return factory;
        """)
    private static native JSObject lookup(JSObject factories, String identity);
}
