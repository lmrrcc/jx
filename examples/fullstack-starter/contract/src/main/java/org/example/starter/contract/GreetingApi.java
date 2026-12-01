package org.example.starter.contract;

import jx.http.HttpApi;
import jx.http.Post;

/** The single definition of the greeting's HTTP path and wire records. */
@HttpApi
public interface GreetingApi {
    @Post("/api/greeting")
    GreetingResponse greet(GreetingRequest request);
}
