package jx.fixture.rsc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import jx.BinaryValue;
import jx.ClientReference;
import jx.NativeClientPropsContract;
import jx.WireCodec;

/** Explicit bounded layout; each native kind has a separate value and alias slot. */
public record BinaryKindsProps(String label,List<BinaryValue> values,List<BinaryValue> aliases) {
    public static final List<BinaryValue.Kind> KINDS=List.of(BinaryValue.Kind.INT8_ARRAY,BinaryValue.Kind.UINT8_CLAMPED_ARRAY,
            BinaryValue.Kind.INT16_ARRAY,BinaryValue.Kind.UINT16_ARRAY,BinaryValue.Kind.INT32_ARRAY,BinaryValue.Kind.UINT32_ARRAY,
            BinaryValue.Kind.FLOAT32_ARRAY,BinaryValue.Kind.FLOAT64_ARRAY,BinaryValue.Kind.BIGINT64_ARRAY,
            BinaryValue.Kind.BIGUINT64_ARRAY,BinaryValue.Kind.DATA_VIEW);
    private static final List<NativeClientPropsContract.BinarySlot<BinaryKindsProps>> VALUES=slots(false), ALIASES=slots(true);
    @ClientReference(id="binary-kinds.client.v1",module="counter-client",exportName="BinaryKindsViewer",propsSchema="binary-kinds-props.v1")
    public static final NativeClientPropsContract<BinaryKindsProps,String> CONTRACT=contract();
    public BinaryKindsProps {
        label=label(label);values=List.copyOf(values);aliases=List.copyOf(aliases);
        if(values.size()!=KINDS.size()||aliases.size()!=KINDS.size())throw new IllegalArgumentException("Binary kind count differs");
        for(int index=0;index<KINDS.size();index++)if(values.get(index).kind()!=KINDS.get(index)||aliases.get(index).kind()!=KINDS.get(index))
            throw new IllegalArgumentException("Binary kind differs");
    }
    private static List<NativeClientPropsContract.BinarySlot<BinaryKindsProps>> slots(boolean alias) {
        var result=new ArrayList<NativeClientPropsContract.BinarySlot<BinaryKindsProps>>();
        for(int index=0;index<KINDS.size();index++){
            int selected=index;
            Function<BinaryKindsProps,BinaryValue> getter=props->(alias?props.aliases():props.values()).get(selected);
            result.add(new NativeClientPropsContract.BinarySlot<>((alias?"alias":"value")+index,KINDS.get(index),64,getter));
        }
        return List.copyOf(result);
    }
    private static NativeClientPropsContract<BinaryKindsProps,String> contract() {
        var slots=new ArrayList<NativeClientPropsContract.Slot<BinaryKindsProps>>();slots.addAll(VALUES);slots.addAll(ALIASES);
        return new NativeClientPropsContract<>("binary-kinds.client.v1","binary-kinds-props.v1",new WireCodec<>() {
            public String schema(){return "binary-kinds-label.v1";}
            public String encode(String value){return label(value);}
            public String decode(String value){return label(value);}
        },BinaryKindsProps::label,slots,(label,reader)->{
            var values=new ArrayList<BinaryValue>();var aliases=new ArrayList<BinaryValue>();
            for(var field:VALUES)values.add(reader.get(field));
            for(var field:ALIASES)aliases.add(reader.get(field));
            return new BinaryKindsProps(label,values,aliases);
        });
    }
    private static String label(String value){
        if(value==null||!value.matches("[a-z]{1,32}"))throw new IllegalArgumentException("Invalid binary kinds label");
        return value;
    }
    /** Shared test payload bytes; values are interpreted only by the native kind. */
    public static byte[] bytes(BinaryValue.Kind kind){
        int length=kind==BinaryValue.Kind.DATA_VIEW?5:kind.bytesPerElement()*2;
        byte[] bytes=new byte[length];
        for(int index=0;index<length;index++)bytes[index]=(byte)(index*37+128);
        return bytes;
    }
}
