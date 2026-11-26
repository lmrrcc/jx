package jx.fixture.authored;

import jx.react.React;

/** Deliberately observable startup must never run during candidate validation. */
public final class Main {
    static { Probe.initialized(); }
    private Main() {}
    public static void main(String[] arguments) {
        Probe.started();
        React.mountStrict("app", App.JX, null);
    }
}
