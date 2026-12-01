package org.example.starter.server;

import org.example.starter.contract.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Stateless public demo; no account, session, or stored user information. */
@Service
public final class Greetings implements GreetingApi {
    @Override public GreetingResponse greet(GreetingRequest request) {
        String name = request.name().strip();
        if (name.isEmpty() || name.length() > 80)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name must contain 1–80 characters");
        return new GreetingResponse("Hello, " + name + "!");
    }
}
