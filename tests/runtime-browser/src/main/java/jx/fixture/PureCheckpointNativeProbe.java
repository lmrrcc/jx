package jx.fixture;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSBodyImport;
import org.teavm.jso.JSObject;

/** Test-owned public native React control; no JX renderer or checkpoint is involved. */
final class PureCheckpointNativeProbe {
    private PureCheckpointNativeProbe() {}
    static void install() { install(react(), rootFactory()); }

    @JSBody(script = "return Runtime;", imports = @JSBodyImport(alias = "Runtime", fromModule = "react"))
    private static native JSObject react();
    @JSBody(script = "return Client.createRoot;", imports = @JSBodyImport(alias = "Client", fromModule = "react-dom/client"))
    private static native JSObject rootFactory();

    @JSBody(params = {"React", "createRoot"}, script = """
        globalThis.hotPureNativeControl = async function(custom = false) {
            var hadActEnvironment = Object.prototype.hasOwnProperty.call(globalThis, 'IS_REACT_ACT_ENVIRONMENT');
            var previousActEnvironment = globalThis.IS_REACT_ACT_ENVIRONMENT;
            var originalError = console.error, warnings = [], log = [], steps = [];
            var container = document.createElement('div'), root;
            var peer, setTick, setMinimum, setTheme;
            var Theme = React.createContext('light');
            function record(kind, value) { log.push({kind: kind, value: String(value)}); }
            function EffectChild(props) {
                React.useEffect(function() {
                    record('setup', props.count);
                    return function() { record('cleanup', props.count); };
                }, [props.count]);
                return null;
            }
            class Counter extends React.PureComponent {
                static contextType = Theme;
                static getDerivedStateFromProps(props, state) {
                    return props.minimum > state.count ? {count: props.minimum} : null;
                }
                constructor(props) { super(props); this.state = {count: 0}; }
                componentDidMount() { record('mount', this.state.count); }
                componentDidUpdate() { record('commit', this.state.count); }
                empty() { this.setState({}, function() { record('callback', this.state.count); }); }
                setSame() {
                    this.setState({count: this.state.count}, function() { record('callback', this.state.count); });
                }
                addThree() {
                    this.setState(previous => ({count: previous.count + 1}),
                        function() { record('callback', this.state.count); });
                    this.setState(previous => ({count: previous.count + 1}),
                        function() { record('callback', this.state.count); });
                    this.setState(previous => ({count: previous.count + 1}),
                        function() { record('callback', this.state.count); });
                }
                force() { this.forceUpdate(function() { record('callback', this.state.count); }); }
                render() {
                    var value = this.state.count + ':' + this.context;
                    record('render', value);
                    return React.createElement(React.Fragment, null,
                        React.createElement('output', null, value),
                        React.createElement(EffectChild, {count: this.state.count}));
                }
            }
            Counter.displayName = 'hot.PureCheckpoint';
            class PolicyCounter extends Counter {
                shouldComponentUpdate() { return false; }
            }
            PolicyCounter.displayName = 'hot.PureCheckpointPolicy';
            var Type = custom ? PolicyCounter : Counter;
            var ref = value => { peer = value; };
            function App() {
                var tick = React.useState(0), minimum = React.useState(0), theme = React.useState('light');
                setTick = tick[1]; setMinimum = minimum[1]; setTheme = theme[1];
                return React.createElement(Theme.Provider, {value: theme[0]},
                    React.createElement(Type, {minimum: minimum[0], label: 'Pure', ref: ref}));
            }
            globalThis.IS_REACT_ACT_ENVIRONMENT = true;
            console.error = function() {
                var args = Array.from(arguments);
                warnings.push(args.map(String).join(' '));
                originalError.apply(console, args);
            };
            try {
                document.body.append(container);
                root = createRoot(container);
                await React.act(async function() {
                    root.render(React.createElement(React.StrictMode, null, React.createElement(App)));
                });
                var originalPeer = peer, originalDom = container.querySelector('output');
                if (!originalPeer || !originalDom) throw new Error('Native Pure control did not mount');
                async function step(name, operation) {
                    var offset = log.length;
                    await React.act(async function() { operation(); });
                    var dom = container.querySelector('output');
                    steps.push({name: name, state: peer.state.count, dom: dom && dom.textContent,
                        events: log.slice(offset), sameInstance: peer === originalPeer, sameDom: dom === originalDom});
                }
                await step('equal-props', function() { setTick(value => value + 1); });
                await step('empty', function() { peer.empty(); });
                await step('same', function() { peer.setSame(); });
                await step('triple', function() { peer.addThree(); });
                await step('force', function() { peer.force(); });
                await step('context', function() { setTheme('dark'); });
                await step('derived', function() { setMinimum(5); });
                return {steps: steps, warnings: warnings};
            } finally {
                try { if (root) await React.act(async function() { root.unmount(); }); }
                finally {
                    container.remove(); console.error = originalError;
                    if (hadActEnvironment) globalThis.IS_REACT_ACT_ENVIRONMENT = previousActEnvironment;
                    else delete globalThis.IS_REACT_ACT_ENVIRONMENT;
                }
            }
        };
        """)
    private static native void install(JSObject react, JSObject createRoot);
}
