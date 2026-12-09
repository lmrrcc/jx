package jx.spring;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.HandlerMapping;
import static org.junit.jupiter.api.Assertions.*;

class DevelopmentIntegrationTest {
    @Configuration(proxyBeanMethods = false) @EnableAutoConfiguration @Import(Routes.class)
    static class Host {}
    @RestController static class Routes {
        @GetMapping("/api/owned") String api() { return "server-api"; }
        @GetMapping("/custom.js") String asset() { return "server-controller"; }
    }
    @Configuration(proxyBeanMethods = false)
    static class Override {
        @Bean(name = "jxDevelopmentAssets") HandlerMapping disabledByHost() { return request -> null; }
    }
    @Test void disabledByDefaultAndHostCanOverride() {
        for (Class<?>[] sources : List.of(new Class<?>[] { Host.class }, new Class<?>[] { Host.class, Override.class })) {
            var app = new SpringApplication(sources);
            try (var context = sources.length == 1 ? app.run("--server.port=0", "--spring.main.banner-mode=off")
                    : app.run("--server.port=0", "--spring.main.banner-mode=off", "--jx.development.frontend-origin=http://127.0.0.1:1")) {
                assertTrue(context.getBeansOfType(DevelopmentAssets.class).isEmpty());
            }
        }
    }
    @Test void localProxyPreservesRoutingStreamingAndCredentialBoundary() throws Exception {
        var headers = new AtomicReference<com.sun.net.httpserver.Headers>();
        var frontend = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 8);
        frontend.createContext("/", exchange -> {
            headers.set(exchange.getRequestHeaders());
            String content = exchange.getRequestURI().getPath().equals("/__jx_dev/events") ? "data: {\"version\":1}\n\n" : "frontend-asset";
            byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", content.startsWith("data:") ? "text/event-stream" : "text/plain");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        frontend.start();
        try (var context = new SpringApplication(Host.class).run("--server.port=0", "--spring.main.banner-mode=off",
                "--jx.development.frontend-origin=http://127.0.0.1:" + frontend.getAddress().getPort());
             var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()) {
            String origin = "http://127.0.0.1:" + context.getEnvironment().getProperty("local.server.port");
            var asset = get(client, origin + "/application.js", "Cookie", "session=private");
            assertEquals(200, asset.statusCode());
            assertEquals("frontend-asset", asset.body());
            assertNull(headers.get().getFirst("Cookie"));
            assertNull(headers.get().getFirst("Authorization"));
            assertEquals("no-store", asset.headers().firstValue("Cache-Control").orElseThrow());
            assertEquals("server-controller", get(client, origin + "/custom.js").body());
            assertEquals("server-api", get(client, origin + "/api/owned").body());
            assertEquals(404, get(client, origin + "/api/missing").statusCode());
            assertEquals(404, get(client, origin + "/missing-route").statusCode());
            assertEquals("data: {\"version\":1}\n\n", get(client, origin + "/__jx_dev/events").body());
            assertEquals(403, get(client, origin + "/application.js", "Origin", "https://foreign.example").statusCode());
            assertEquals(200, get(client, origin + "/application.js", "Origin", origin).statusCode());
            var post = client.send(HttpRequest.newBuilder(URI.create(origin + "/application.js"))
                    .timeout(Duration.ofSeconds(3)).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(405, post.statusCode());
            assertEquals("GET, HEAD", post.headers().firstValue("Allow").orElseThrow());
        } finally { frontend.stop(0); }
    }
    /** An open event stream must end when the handler stops, not when the bean is destroyed:
     * graceful shutdown waits for active requests between those two moments. */
    @Test void stoppingEndsAnOpenEventStreamWhileTheApplicationKeepsServing() throws Exception {
        var release = new java.util.concurrent.CountDownLatch(1);
        var frontend = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 8);
        frontend.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        frontend.createContext("/", exchange -> {
            if (!exchange.getRequestURI().getPath().equals("/__jx_dev/events")) {
                byte[] bytes = "frontend-asset".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                try (var out = exchange.getResponseBody()) { out.write(bytes); }
                return;
            }
            exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, 0);
            try (var out = exchange.getResponseBody()) {
                out.write("data: {\"version\":1}\n\n".getBytes(StandardCharsets.UTF_8)); out.flush();
                release.await();
            } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        });
        frontend.start();
        try (var context = new SpringApplication(Host.class).run("--server.port=0", "--spring.main.banner-mode=off",
                "--jx.development.frontend-origin=http://127.0.0.1:" + frontend.getAddress().getPort());
             var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()) {
            String origin = "http://127.0.0.1:" + context.getEnvironment().getProperty("local.server.port");
            var assets = context.getBean(DevelopmentAssets.class);
            assertTrue(assets.isRunning());
            assertEquals(org.springframework.context.SmartLifecycle.DEFAULT_PHASE, assets.getPhase());
            var events = client.send(HttpRequest.newBuilder(URI.create(origin + "/__jx_dev/events")).GET().build(),
                    HttpResponse.BodyHandlers.ofInputStream());
            var stream = events.body();
            String first = "data: {\"version\":1}\n\n";
            assertEquals(first, new String(stream.readNBytes(first.length()), StandardCharsets.UTF_8));
            assets.stop();
            // The frontend still holds its side open; only the stopped handler can end this read.
            // The aborted response surfaces as end of stream or as an I/O error, also on close.
            try (stream) { while (stream.read() != -1) { } } catch (java.io.IOException ended) { }
            assertFalse(assets.isRunning());
            assertEquals(503, get(client, origin + "/application.js").statusCode());
            assertEquals(503, get(client, origin + "/__jx_dev/backend").statusCode());
            assertEquals("server-api", get(client, origin + "/api/owned").body());
            assets.start();
            assertEquals("frontend-asset", get(client, origin + "/application.js").body());
        } finally { release.countDown(); frontend.stop(0); }
    }
    @Test void invalidOriginsAreRejectedBeforeOpeningAProxy() {
        for (String origin : List.of("https://127.0.0.1:1234", "http://example.com:1234", "http://localhost:1234",
                "http://127.0.0.1", "http://127.0.0.1:1234/path", "http://user@127.0.0.1:1234", "http://127.0.0.1:1234?x=1"))
            assertThrows(IllegalArgumentException.class, () -> new DevelopmentAssets(origin), origin);
    }
    private static HttpResponse<String> get(HttpClient client, String url, String... headers) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(3)).GET();
        if (headers.length > 0) request.headers(headers);
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
