package org.example.starter.web;

import jx.react.React;
import jx.router.Router;

/** Route selection is Java; actual React owns components and hook state. */
public final class Main {
    private Main() {}
    public static void main(String[] arguments) {
        try (var location = new Router()) {
            if (location.snapshot().path().equals("/api-demo")) React.mountStrict("root", ApiDemo.JX, null);
            else React.mountStrict("root", App.JX, null);
        }
    }
}
