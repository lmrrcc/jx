package jx.fixture.rsc.client;

import jx.BinaryValue;
import jx.Views;
import jx.fixture.rsc.BinaryProps;
import jx.fixture.rsc.BinaryPropsReferences;
import jx.react.React;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSBody;

final class BinaryPropsProbe {
    private BinaryPropsProbe() {}
    @JSFunctor interface Identity extends JSObject { boolean same(JSObject source); }
    static JSObject element(JSObject reference) {
        byte[] bytes={(byte)255,(byte)128,65};
        BinaryValue first=React.binary(BinaryValue.Kind.UINT8_ARRAY,bytes);
        BinaryValue other=React.binary(BinaryValue.Kind.UINT8_ARRAY,bytes);
        bytes[0]=0;
        return React.element(Views.component(BinaryPropsReferences.bindCONTRACT(reference),new BinaryProps("alpha",first,first,other,
                React.binary(BinaryValue.Kind.ARRAY_BUFFER,new byte[]{0,(byte)255,(byte)128,65,90,7}))));
    }
    static boolean same(JSObject first, JSObject second) { return React.binary(first)==React.binary(second); }
    static int read(JSObject source, int index) { return React.binary(source).unsignedByte(index); }
    static void write(JSObject source, int index, int value) { React.binary(source).setUnsignedByte(index,value); }
    static int copyLength(JSObject source, int maximum) { return React.binary(source).readBytes(maximum).length; }
    static int length(JSObject source) { return React.binary(source).byteLength(); }
    static JSObject identity(JSObject source) {
        BinaryValue captured=React.binary(source);
        Identity compare=other->captured==React.binary(other);
        return nativeIdentity(compare);
    }
    @JSBody(params="compare",script="return compare;")
    private static native JSObject nativeIdentity(Identity compare);
    static int factory(String mode) {
        return switch(mode) {
            case "empty" -> React.binary(BinaryValue.Kind.ARRAY_BUFFER,new byte[0]).byteLength();
            case "null-kind" -> React.binary(null,new byte[0]).byteLength();
            case "null-bytes" -> React.binary(BinaryValue.Kind.UINT8_ARRAY,null).byteLength();
            case "oversize" -> React.binary(BinaryValue.Kind.UINT8_ARRAY,new byte[8*1024*1024+1]).byteLength();
            default -> throw new IllegalArgumentException("Unknown binary factory mode");
        };
    }
}
