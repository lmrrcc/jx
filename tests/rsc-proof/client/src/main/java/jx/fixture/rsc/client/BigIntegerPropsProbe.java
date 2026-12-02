package jx.fixture.rsc.client;

import jx.Views;
import jx.fixture.rsc.BigIntegerProps;
import jx.fixture.rsc.BigIntegerPropsReferences;
import jx.fixture.rsc.BigIntegerValues;
import jx.react.React;
import org.teavm.jso.JSObject;

/** Actual public sender; values are constructed in Java without a native Number. */
final class BigIntegerPropsProbe {
    private BigIntegerPropsProbe() {}
    static JSObject element(JSObject reference, String mode) {
        return React.element(Views.component(BigIntegerPropsReferences.bindCONTRACT(reference),
                new BigIntegerProps("alpha",BigIntegerValues.value(mode))));
    }
}
