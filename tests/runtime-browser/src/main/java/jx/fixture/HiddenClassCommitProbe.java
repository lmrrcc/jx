package jx.fixture;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSBodyImport;
import org.teavm.jso.JSObject;

/** Native React control: observations only, never a replacement checkpoint algorithm. */
final class HiddenClassCommitProbe {
    private HiddenClassCommitProbe() {}
    static void install() { install(react(), rootFactory()); }
    @JSBody(script = "return Runtime;", imports = @JSBodyImport(alias = "Runtime", fromModule = "react"))
    private static native JSObject react();
    @JSBody(script = "return Client.createRoot;", imports = @JSBodyImport(alias = "Client", fromModule = "react-dom/client"))
    private static native JSObject rootFactory();
    @JSBody(params = {"React", "createRoot"}, script = """
        globalThis.hiddenClassCommitProbe = async function(kind) {
            if (!['normal', 'skip', 'pure'].includes(kind)) throw Error('Unknown native class kind');
            var previous = globalThis.IS_REACT_ACT_ENVIRONMENT;
            globalThis.IS_REACT_ACT_ENVIRONMENT = true;
            var container = document.createElement('div'); document.body.append(container);
            var root = createRoot(container), peer, attached = null, firstPeer, firstNode;
            var setVisible, setPresent, setMinimum, pulseChild, release;
            var gate = new Promise(resolve => { release = resolve; });
            var released = false, events = [], steps = [], attempt = 0;
            var log = (kind, value) => events.push({kind: kind, value: value});
            var profiler = (id, phase) => log('profiler:' + id, {phase: phase, sampledState: peer?.state.count ?? null});
            var ref = value => { attached = value; if (value) peer = value; log('ref', value ? 'attach' : 'detach'); };
            function Child(props) {
                var pair = React.useState(0); pulseChild = () => pair[1](n => n + 1);
                React.useInsertionEffect(() => {
                    log('child:insertion', props.count + ':' + pair[0]);
                    return () => log('child:insertion-cleanup', props.count + ':' + pair[0]);
                });
                React.useLayoutEffect(() => {
                    log('child:layout', props.count + ':' + pair[0]);
                    return () => log('child:layout-cleanup', props.count + ':' + pair[0]);
                });
                React.useEffect(() => {
                    log('child:effect', props.count + ':' + pair[0]);
                    return () => log('child:effect-cleanup', props.count + ':' + pair[0]);
                });
                if (props.count === 99 && !released) {
                    log('child:suspend', props.count); throw gate;
                }
                return React.createElement('output', {'data-probe': 'value'}, props.count + ':' + pair[0]);
            }
            var Base = kind === 'pure' ? React.PureComponent : React.Component;
            class Counter extends Base {
                constructor(props) { super(props); this.state = {count: 0}; }
                static getDerivedStateFromProps(props, state) {
                    log('class:derive', {minimum: props.minimum, count: state.count});
                    return props.minimum > state.count ? {count: props.minimum} : null;
                }
                componentDidMount() { log('class:mount', this.state.count); }
                componentDidUpdate() { log('class:commit', this.state.count); }
                componentWillUnmount() { log('class:unmount', this.state.count); }
                render() { log('class:render', this.state.count); return React.createElement(Child, {count: this.state.count}); }
            }
            if (kind === 'skip') Counter.prototype.shouldComponentUpdate = function() { log('class:skip', this.state.count); return false; };
            function Owner(props) {
                var ownAttempt = ++attempt;
                log('owner:render', ownAttempt);
                React.useInsertionEffect(() => {
                    log('owner:insertion', ownAttempt);
                    return () => log('owner:insertion-cleanup', ownAttempt);
                });
                return React.createElement(React.Profiler, {id: 'inner', onRender: profiler},
                    React.createElement(Counter, {minimum: props.minimum, ref: ref}));
            }
            function App() {
                var visible = React.useState(true), present = React.useState(true), minimum = React.useState(0);
                setVisible = visible[1]; setPresent = present[1]; setMinimum = minimum[1];
                return React.createElement(React.Profiler, {id: 'outer', onRender: profiler},
                    React.createElement(React.Activity, {mode: visible[0] ? 'visible' : 'hidden'},
                        present[0] ? React.createElement(React.Suspense, {fallback: React.createElement('p', null, 'pending')},
                            React.createElement(Owner, {minimum: minimum[0]})) : null));
            }
            function sample(name, offset) {
                var node = container.querySelector('[data-probe=value]');
                steps.push({name: name, events: events.slice(offset), state: peer.state.count,
                    dom: node?.textContent ?? null, attached: attached === peer,
                    samePeer: peer === firstPeer, sameNode: node === firstNode,
                    hidden: node ? getComputedStyle(node).display === 'none' : null});
            }
            async function step(name, action) {
                var offset = events.length;
                await React.act(async () => action());
                sample(name, offset);
            }
            try {
                await React.act(async () => root.render(React.createElement(React.StrictMode, null, React.createElement(App))));
                firstPeer = peer; firstNode = container.querySelector('[data-probe=value]');
                await step('hide', () => setVisible(false));
                await step('hidden-own', () => peer.setState({count: 1}, () => log('class:callback', peer.state.count)));
                await step('hidden-empty', () => peer.setState({}, () => log('class:empty-callback', peer.state.count)));
                await step('hidden-derived', () => setMinimum(2));
                await step('reveal', () => setVisible(true));
                if (kind !== 'skip') {
                    await step('suspended-derived', () => React.startTransition(() => setMinimum(99)));
                    await step('retained-descendant', () => pulseChild());
                    await step('cancel-derived', () => setMinimum(2));
                    released = true;
                    await step('release-abandoned', () => release());
                }
                await step('hide-again', () => setVisible(false));
                await step('hidden-before-delete', () => peer.setState({count: 3}, () => log('deleted:callback', peer.state.count)));
                await step('delete-hidden', () => setPresent(false));
                await step('show-deleted', () => setVisible(true));
                await step('remount', () => setPresent(true));
                return {kind: kind, steps: steps};
            } finally {
                released = true; release();
                await React.act(async () => root.unmount());
                container.remove(); globalThis.IS_REACT_ACT_ENVIRONMENT = previous;
            }
        };
        """)
    private static native void install(JSObject react, JSObject rootFactory);
}
