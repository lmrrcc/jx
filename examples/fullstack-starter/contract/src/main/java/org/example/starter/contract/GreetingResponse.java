package org.example.starter.contract;

/** Public greeting result, shared by the generated browser and server adapters. */
public record GreetingResponse(String message) {
    public GreetingResponse { java.util.Objects.requireNonNull(message, "message"); }
}
