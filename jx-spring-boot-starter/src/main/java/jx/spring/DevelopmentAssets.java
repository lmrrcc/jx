package jx.spring;

import jakarta.servlet.http.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.Ordered;
import org.springframework.web.HttpRequestHandler;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.HandlerMapping;

/**
 * Last-resort static/dev handler ahead of classpath resources. Not an application controller.
 *
 * <p>Lifecycle: the handler stops in the default phase, before the web server's graceful
 * shutdown starts waiting for active requests. Stopping ends every proxied response,
 * including the long-lived event stream, and answers new requests with 503, so an open
 * development stream never holds the application's shutdown. A later start accepts
 * requests again; {@link #destroy()} is final.
 */
final class DevelopmentAssets implements HandlerMapping, HttpRequestHandler, Ordered, SmartLifecycle, DisposableBean {
    private final URI origin;
    private final HttpClient client;
    private final ScheduledThreadPoolExecutor deadlines = new ScheduledThreadPoolExecutor(1,
            Thread.ofPlatform().daemon().name("jx-development-response-deadlines").factory());
    private final Semaphore requests = new Semaphore(12);
    private final Semaphore streams = new Semaphore(8);
    private final Set<InputStream> bodies = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicBoolean running = new AtomicBoolean();

    DevelopmentAssets(String address) {
        URI parsed = URI.create(address);
        if (!"http".equals(parsed.getScheme()) || !"127.0.0.1".equals(parsed.getHost())
                || parsed.getPort() < 1 || parsed.getPort() > 65535 || parsed.getUserInfo() != null
                || parsed.getRawQuery() != null || parsed.getFragment() != null
                || !(parsed.getRawPath().isEmpty() || parsed.getRawPath().equals("/"))) {
            throw new IllegalArgumentException("JX frontend origin must be http://127.0.0.1:<port> with no credentials or path");
        }
        origin = URI.create("http://127.0.0.1:" + parsed.getPort());
        deadlines.setRemoveOnCancelPolicy(true);
        client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NEVER).version(HttpClient.Version.HTTP_1_1).build();
    }
    @Override public int getOrder() { return Ordered.LOWEST_PRECEDENCE - 2; }
    @Override public HandlerExecutionChain getHandler(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path.equals("/api") || path.startsWith("/api/")) return null;
        // Explicit MVC routes forward to /index.html. Unknown extensionless routes remain 404.
        if (!path.startsWith("/__jx_dev/") && !path.contains(".")) return null;
        return new HandlerExecutionChain(this);
    }
    @Override public void handleRequest(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!allowed(request)) { response.setStatus(403); return; }
        if (!request.getMethod().equals("GET") && !request.getMethod().equals("HEAD")) {
            response.setHeader("Allow", "GET, HEAD"); response.setStatus(405); return;
        }
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        // Also covers the readiness endpoint: the coordinator sees this process only once it serves.
        if (!running.get() || closed.get()) { response.setStatus(503); return; }
        if (request.getRequestURI().equals("/__jx_dev/backend")) {
            response.setContentType("application/json");
            response.getWriter().write("{\"protocol\":1,\"pid\":" + ProcessHandle.current().pid() + "}");
            return;
        }
        boolean stream = request.getRequestURI().equals("/__jx_dev/events");
        if (!requests.tryAcquire()) { response.setStatus(503); return; }
        boolean acquiredStream = false;
        try {
            if (stream && !(acquiredStream = streams.tryAcquire())) { response.setStatus(503); return; }
            String suffix = request.getRequestURI() + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
            URI target;
            try { target = URI.create(origin.toASCIIString() + suffix); }
            catch (IllegalArgumentException invalid) { response.setStatus(400); return; }
            var outgoing = HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(40))
                    .method(request.getMethod(), HttpRequest.BodyPublishers.noBody()).build();
            HttpResponse<InputStream> incoming;
            try { incoming = client.send(outgoing, HttpResponse.BodyHandlers.ofInputStream()); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); response.setStatus(503); return; }
            catch (IOException unavailable) { response.setStatus(502); return; }
            java.util.concurrent.ScheduledFuture<?> deadline;
            try {
                deadline = deadlines.schedule(() -> {
                    try { incoming.body().close(); } catch (IOException ignored) { }
                }, 40, TimeUnit.SECONDS);
            } catch (RejectedExecutionException closing) {
                incoming.body().close(); response.setStatus(503); return;
            }
            try (var body = incoming.body()) {
                bodies.add(body);
                if (!running.get() || closed.get()) { response.setStatus(503); return; }
                response.setStatus(incoming.statusCode());
                incoming.headers().firstValue("Content-Type").ifPresent(response::setContentType);
                if (request.getMethod().equals("HEAD")) return;
                byte[] buffer = new byte[8192];
                long transferred = 0;
                for (int count; (count = body.read(buffer)) != -1;) {
                    if ((transferred += count) > 32L * 1024 * 1024) throw new IOException("Development response exceeds 32 MiB");
                    response.getOutputStream().write(buffer, 0, count);
                    if (stream) response.flushBuffer();
                }
            } finally { deadline.cancel(false); bodies.remove(incoming.body()); }
        } finally {
            if (acquiredStream) streams.release();
            requests.release();
        }
    }
    private static boolean allowed(HttpServletRequest request) {
        String host = request.getHeader("Host");
        String expected = "127.0.0.1:" + request.getLocalPort();
        String alternate = "localhost:" + request.getLocalPort();
        if (!expected.equals(host) && !alternate.equals(host)) return false;
        String origin = request.getHeader("Origin");
        if (origin != null && !origin.equals("http://" + host)) return false;
        try { return InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress(); }
        catch (UnknownHostException invalid) { return false; }
    }
    @Override public void start() { if (!closed.get()) running.set(true); }
    @Override public void stop() {
        running.set(false);
        for (InputStream body : bodies) try { body.close(); } catch (IOException ignored) { }
    }
    @Override public boolean isRunning() { return running.get(); }
    @Override public void destroy() {
        if (!closed.compareAndSet(false, true)) return;
        stop();
        deadlines.shutdownNow();
        client.shutdownNow();
    }
}
