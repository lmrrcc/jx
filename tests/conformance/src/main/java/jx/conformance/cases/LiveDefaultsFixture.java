package jx.conformance.cases;

import java.util.List;
import java.util.Set;
import jx.*;
import jx.conformance.Bench;
import jx.react.React;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Compiling Java consumer of identity-preserving class default assignment. */
public final class LiveDefaultsFixture {
    private LiveDefaultsFixture() {}
    public record Props(String id, Presence<String> label) {}
    public record Model(int count, String derived) {}
    private static final ClassSchema.Field<Props,String> ID = ClassSchema.field("id", ClassSchema.STRING, Props::id);
    private static final ClassSchema.Field<Props,String> LABEL = ClassSchema.optionalField("label", ClassSchema.STRING.nullable(), Props::label);
    private static final ClassSchema<Props> PROPS = new ClassSchema<>(List.of(ID,LABEL), r -> new Props(r.get(ID),r.find(LABEL)));
    private static final ClassSchema.Field<Model,Integer> COUNT = ClassSchema.field("count",ClassSchema.INTEGER,Model::count);
    private static final ClassSchema.Field<Model,String> DERIVED = ClassSchema.field("derived",ClassSchema.STRING,Model::derived);
    private static final ClassSchema<Model> MODEL = new ClassSchema<>(List.of(COUNT,DERIVED), r -> new Model(r.get(COUNT),r.get(DERIVED)));
    private static final ClassComponentType<Props,Model,NormalPeer> NORMAL = ClassComponentType.normal("NormalLiveDefaults",PROPS,MODEL,NormalPeer::new,Set.of())
            .withDefaultProps(defaults("first")).withDerivedStateFromProps((p,s) -> MODEL.patch().set(DERIVED,label(p)));
    private static final ClassComponentType<Props,Model,PurePeer> PURE = ClassComponentType.pure("PureLiveDefaults",PROPS,MODEL,PurePeer::new,Set.of())
            .withDefaultProps(defaults("first")).withDerivedStateFromProps((p,s) -> MODEL.patch().set(DERIVED,label(p)));
    private static final ComponentType<JSObject> RETAINED = React.binding("RetainedElement", passthrough(), LiveDefaultsFixture::elementProps);
    private static ClassProps<Props> defaults(String value) { return ClassProps.empty(PROPS).set(LABEL,value); }
    private static ClassComponentType<Props,Model,?> type(boolean pure) { return pure ? PURE : NORMAL; }
    public static View fresh(boolean pure, String id, boolean explicitNull) {
        var input = ClassProps.empty(PROPS).set(ID,id);
        var original = Views.classPropsView(type(pure),input);
        return Views.cloneClassProps(original, explicitNull ? ClassProps.empty(PROPS).set(LABEL,null) : ClassProps.empty(PROPS).undefined(LABEL));
    }
    public static JSObject retained(boolean pure, String id, boolean raw) {
        View view = raw ? fresh(pure,id,false) : Views.classPropsView(type(pure),ClassProps.empty(PROPS).set(ID,id));
        return React.element(view);
    }
    public static View retained(JSObject element) { return Views.component(RETAINED,element); }
    public static void replace(String value) {
        NORMAL.setDefaultProps(value == null ? null : defaults(value));
        PURE.setDefaultProps(value == null ? null : defaults(value));
    }
    public static String rejectLockedAssignment() {
        JSObject constructor = constructor(React.element(fresh(false,"probe",false)));
        writable(constructor,false);
        String error = "assignment incorrectly succeeded";
        try { NORMAL.setDefaultProps(defaults("blocked")); }
        catch (RuntimeException failure) { error = "rejected"; }
        finally { writable(constructor,true); }
        return error + ":" + label(new Props("probe",NORMAL.defaultProps().find(LABEL))) + ":" + nativeLabel(constructor);
    }
    private static String label(Props props) {
        return switch(props.label()) {
            case Presence.Absent<String> ignored -> "absent";
            case Presence.Undefined<String> ignored -> "undefined";
            case Presence.Present<String> value -> String.valueOf(value.value());
        };
    }
    public static final class NormalPeer extends ClassComponent<Props,Model,Void> {
        private final String constructed;
        NormalPeer(Props props) { super(props,new Model(0,"initial")); constructed=label(props); }
        @Override public View render() { return renderPeer(this,constructed); }
    }
    public static final class PurePeer extends PureComponent<Props,Model,Void> {
        private final String constructed;
        PurePeer(Props props) { super(props,new Model(0,"initial")); constructed=label(props); }
        @Override public View render() { return renderPeer(this,constructed); }
    }
    private static View renderPeer(ClassComponent<Props,Model,?> peer,String constructed) {
        Bench.log("live-default-render:"+peer.props().id());
        return Views.element("section",Attributes.create().attr("data-testid",peer.props().id()),
                Views.element("output",Attributes.create(),label(peer.props())+"|"+peer.state().count()+"|"+peer.state().derived()+"|"+constructed),
                Views.element("button",Attributes.create().on("onClick",event -> peer.setState((s,p) -> MODEL.patch().set(COUNT,s.count()+1))),"Increment "+peer.props().id()),
                Views.element("button",Attributes.create().on("onClick",event -> peer.forceUpdate()),"Force "+peer.props().id()));
    }
    @JSBody(script="return function RetainedElement(props) { return props.element; };")
    private static native JSObject passthrough();
    @JSBody(params="element",script="return {element:element};")
    private static native JSObject elementProps(JSObject element);
    @JSBody(params="element",script="return element.type;")
    private static native JSObject constructor(JSObject element);
    @JSBody(params={"constructor","value"},script="Object.defineProperty(constructor,'defaultProps',{writable:value});")
    private static native void writable(JSObject constructor, boolean value);
    @JSBody(params="constructor",script="return String(constructor.defaultProps.label);")
    private static native String nativeLabel(JSObject constructor);
}
