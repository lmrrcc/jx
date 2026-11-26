package jx.fixture.rsc.client;

import java.util.ArrayList;
import jx.BinaryValue;
import jx.Views;
import jx.fixture.rsc.BinaryKindsProps;
import jx.fixture.rsc.BinaryKindsPropsReferences;
import jx.react.React;
import org.teavm.jso.JSObject;

final class BinaryKindsProbe {
    private BinaryKindsProbe(){}
    static JSObject element(JSObject reference){
        var values=new ArrayList<BinaryValue>();
        for(var kind:BinaryKindsProps.KINDS){
            byte[] input=BinaryKindsProps.bytes(kind);
            values.add(React.binary(kind,input));input[0]=0;
        }
        return React.element(Views.component(BinaryKindsPropsReferences.bindCONTRACT(reference),
                new BinaryKindsProps("alpha",values,values)));
    }
    static int factory(String name,int length){return React.binary(BinaryValue.Kind.valueOf(name),new byte[length]).byteLength();}
}
