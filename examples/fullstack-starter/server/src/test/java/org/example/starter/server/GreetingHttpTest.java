package org.example.starter.server;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.example.starter.contract.GreetingApi;
import org.example.starter.contract.GreetingApiSpring;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

/** The generated adapter is exercised through the real HTTP server. */
class GreetingHttpTest {
    @Test void validGreetingStrictInputAndSchemaMismatch() throws Exception {
        var application = new SpringApplication(Application.class, CountedOperation.class);
        try (var context = application.run("--server.port=0", "--spring.main.banner-mode=off")) {
            String origin = "http://127.0.0.1:" + context.getEnvironment().getProperty("local.server.port");
            AtomicInteger calls = context.getBean(AtomicInteger.class);
            try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
                var response = post(client, origin, "{\"name\":\"Ada\"}", GreetingApiSpring.SCHEMA);
                assertEquals(200, response.statusCode(), response.body());
                var body = JsonMapper.builder().build().readTree(response.body());
                assertEquals(GreetingApiSpring.SCHEMA, body.get("schema").stringValue());
                assertEquals("Hello, Ada!", body.get("value").get("message").stringValue());
                assertEquals(1, calls.get());
                assertEquals(409, post(client, origin, "{\"name\":\"Ada\"}", "obsolete").statusCode());
                assertEquals(1, calls.get(), "A stale schema must fail before the operation runs");
                for (String json : List.of("{}", "{\"name\":null}", "{\"name\":12}", "{\"name\":\"Ada\",\"extra\":true}",
                        "{\"name\":\"Ada\",\"name\":\"Other\"}", "{\"name\":\"Ada\"} {}", "null")) {
                    assertEquals(400, post(client, origin, json, GreetingApiSpring.SCHEMA).statusCode(), json);
                }
                assertEquals(1, calls.get(), "Invalid wire bodies must not invoke application logic");
                assertEquals(413, post(client, origin, "{\"name\":\"" + "x".repeat(1_048_576) + "\"}", GreetingApiSpring.SCHEMA).statusCode());
                assertEquals(1, calls.get());
                assertEquals(400, post(client, origin, "{\"name\":\" \"}", GreetingApiSpring.SCHEMA).statusCode());
                for (String path : List.of("/api/missing", "/missing.js")) {
                    assertEquals(404, client.send(HttpRequest.newBuilder(URI.create(origin + path)).timeout(Duration.ofSeconds(5)).GET().build(),
                            HttpResponse.BodyHandlers.ofString()).statusCode());
                }
            }
        }
    }
    @Configuration(proxyBeanMethods = false)
    static class CountedOperation {
        @Bean AtomicInteger calls() { return new AtomicInteger(); }
        @Bean @Primary GreetingApi counted(Greetings application, AtomicInteger calls) {
            return request -> { calls.incrementAndGet(); return application.greet(request); };
        }
    }
    private HttpResponse<String> post(HttpClient client, String origin, String body, String schema) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(origin + "/api/greeting"))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .header("X-JX-Schema", schema).POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
