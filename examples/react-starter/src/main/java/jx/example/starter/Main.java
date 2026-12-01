package jx.example.starter;

import jx.react.React;

/** Java entry point; React owns the functional component and its hook state. */
public final class Main {
    private Main() {}
    public static void main(String[] arguments) { React.mountStrict("root", App.JX, null); }
}
