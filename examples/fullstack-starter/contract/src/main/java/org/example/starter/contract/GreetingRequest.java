package org.example.starter.contract;

/** Required UTF-16 name; no server or browser runtime dependency. */
public record GreetingRequest(String name) {
    public GreetingRequest { java.util.Objects.requireNonNull(name, "name"); }
}
