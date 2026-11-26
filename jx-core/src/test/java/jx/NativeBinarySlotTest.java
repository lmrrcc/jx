package jx;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeBinarySlotTest {
    @Test void nativeKindAndCeilingAreExplicitInTheSharedLayout() {
        for (BinaryValue.Kind kind : BinaryValue.Kind.values()) {
            for (int limit : new int[]{0,16,8*1024*1024}) {
                var slot=new NativeClientPropsContract.BinarySlot<BinaryValue>("bytes",kind,limit,value->value);
                assertEquals(NativeClientPropsContract.Kind.BINARY,slot.metadata().kind());
                assertEquals(Integer.toString(limit),slot.metadata().input());
                assertEquals(kind==BinaryValue.Kind.ARRAY_BUFFER?"arraybuffer.v1":"uint8array.v1",slot.metadata().output());
            }
            for(int limit:new int[]{-1,8388609,Integer.MAX_VALUE})assertThrows(IllegalArgumentException.class,
                    ()->new NativeClientPropsContract.BinarySlot<BinaryValue>("bytes",kind,limit,value->value));
        }
        assertThrows(NullPointerException.class,()->new NativeClientPropsContract.BinarySlot<BinaryValue>("bytes",null,1,value->value));
        assertThrows(NullPointerException.class,()->new NativeClientPropsContract.BinarySlot<BinaryValue>("bytes",BinaryValue.Kind.UINT8_ARRAY,1,null));
    }
    @Test void malformedTransportMetadataCannotBroadenTheBinaryContract() {
        for(String limit:new String[]{"-1","01","8388609","99999999","unknown"})
            assertThrows(IllegalArgumentException.class,()->new NativeClientPropsContract.Metadata("bytes",
                    NativeClientPropsContract.Kind.BINARY,"",limit,"uint8array.v1"));
        for(String shape:new String[]{"","Uint8Array","dataview.v1","arraybuffer.v2"})
            assertThrows(IllegalArgumentException.class,()->new NativeClientPropsContract.Metadata("bytes",
                    NativeClientPropsContract.Kind.BINARY,"","16",shape));
        assertThrows(IllegalArgumentException.class,()->new NativeClientPropsContract.Metadata("bytes",
                NativeClientPropsContract.Kind.BINARY,"authority","16","uint8array.v1"));
    }
}
