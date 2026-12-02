package jx.maven;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicReference;

/** Loopback development server. Publishes complete successful builds atomically. */
final class DevServer implements AutoCloseable {
    record Status(long version, String state, long resources, long reload) {
        Status(long version, String state) { this(version, state, 0, 0); }
        Status state(String next) { return new Status(version, next, resources, reload); }
    }
    private record Assets(Map<String, byte[]> files, Set<String> forbidden) {}
    private static final long MAX_ASSET_BYTES = 32L * 1024 * 1024;
    private final String session = UUID.randomUUID().toString();
    private final HttpServer server;
    private final ExecutorService executor = Executors.newFixedThreadPool(12);
    private final java.util.concurrent.Semaphore streams = new java.util.concurrent.Semaphore(8);
    private final Object updates = new Object();
    private volatile boolean closed;
    private final Path assets;
    private final AtomicReference<Assets> published = new AtomicReference<>(new Assets(Map.of(), Set.of()));
    private record ResourceVersion(long revision, Assets assets) {}
    private final AtomicReference<java.util.List<ResourceVersion>> resources = new AtomicReference<>(java.util.List.of());
    private boolean reloadRequired;
    private final AtomicReference<Status> status;
    private record TextUpdate(long revision, long generation, java.util.List<jx.compiler.DevelopmentTextPlan.Entry> entries) {}
    private final AtomicReference<TextUpdate> textUpdate = new AtomicReference<>(new TextUpdate(0, 0, java.util.List.of()));
    private final String client;
    private final DevelopmentProxy proxy;

    DevServer(Path assets, int port, AtomicReference<Status> status) throws IOException {
        this(assets, port, status, null);
    }
    DevServer(Path assets, int port, AtomicReference<Status> status, String apiOrigin) throws IOException {
        this(assets, port, status, apiOrigin, null);
    }
    DevServer(Path assets, int port, AtomicReference<Status> status, String apiOrigin, String sessionCookie) throws IOException {
        this.assets = assets.toAbsolutePath().normalize(); this.status = status;
        try (var input = DevServer.class.getResourceAsStream("/jx-dev-client.js")) {
            if (input == null) throw new IOException("Missing JX development client");
            client = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        if (status.get().state().equals("ready")) publish();
        if ((apiOrigin == null || apiOrigin.isBlank()) && sessionCookie != null && !sessionCookie.isBlank()) throw new IllegalArgumentException("Session proxy requires an explicit API origin");
        proxy = apiOrigin == null || apiOrigin.isBlank() ? null : new DevelopmentProxy(apiOrigin, java.time.Duration.ofSeconds(15), sessionCookie);
        try { this.server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 32); }
        catch (IOException | RuntimeException failure) { if (proxy != null) proxy.close(); executor.shutdownNow(); throw failure; }
        server.setExecutor(executor);
        server.createContext("/", this::handle);
        server.start();
    }
    int port() { return server.getAddress().getPort(); }

    void signal() { synchronized (updates) { updates.notifyAll(); } }

    private void events(HttpExchange exchange) throws IOException {
        String origin = exchange.getRequestHeaders().getFirst("Origin");
        String host = exchange.getRequestHeaders().getFirst("Host");
        if (origin != null && !origin.equals("http://" + host)) {
            respond(exchange, 403, "text/plain", new byte[0]); return;
        }
        if (!exchange.getRequestMethod().equals("GET") || !streams.tryAcquire()) {
            respond(exchange, 503, "text/plain", new byte[0]); return;
        }
        try {
            exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(200, 0);
            String sent = "";
            // Reconnect periodically; neither event history nor per-client queues are retained.
            long until = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
            while (!closed && System.nanoTime() < until) {
                String next;
                synchronized (updates) {
                    next = statusJson();
                    if (sent.equals(next)) {
                        try { updates.wait(5_000); }
                        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return; }
                        next = statusJson();
                    }
                }
                String message = sent.equals(next) ? ": heartbeat\n\n" : "data: " + next + "\n\n";
                exchange.getResponseBody().write(message.getBytes(StandardCharsets.UTF_8));
                exchange.getResponseBody().flush();
                sent = next;
            }
        } finally { streams.release(); }
    }

    /** No partial build output is visible; failed publication leaves the previous generation running. */
    void publish() throws IOException {
        Map<String, byte[]> next = new HashMap<>();
        Set<String> forbidden = new java.util.HashSet<>();
        Path realRoot = assets.toRealPath();
        try (var paths = Files.walk(assets)) {
            var files = paths.filter(Files::isRegularFile).limit(10_001).toList();
            if (files.size() > 10_000) throw new IOException("Development assets exceed 10,000 files");
            long total = 0;
            for (Path file : files) {
                String name = "/" + assets.relativize(file).toString().replace('\\', '/');
                if (!file.toRealPath().startsWith(realRoot)) { forbidden.add(name); continue; }
                long size = Files.size(file);
                total += size;
                if (size > MAX_ASSET_BYTES || total > 128L * 1024 * 1024)
                    throw new IOException("Development assets exceed 32 MiB per file or 128 MiB total: " + name);
                next.put(name, Files.readAllBytes(file));
            }
        }
        if (!next.containsKey("/index.html")) throw new IOException("Development build did not produce index.html");
        Assets prior = published.get();
        var names = new java.util.HashSet<>(prior.files().keySet()); names.addAll(next.keySet());
        reloadRequired = !prior.files().isEmpty() && names.stream()
                .filter(name -> name.endsWith(".html") || name.endsWith(".mjs") || name.endsWith(".js") && !name.equals("/application.js"))
                .anyMatch(name -> !java.util.Arrays.equals(prior.files().get(name), next.get(name)));
        installResources(new Assets(Map.copyOf(next), Set.copyOf(forbidden)));
        textUpdate.updateAndGet(old -> new TextUpdate(old.revision() + 1, status.get().version() + 1, java.util.List.of()));
    }

    void publishText(jx.compiler.DevelopmentTextPlan plan) {
        textUpdate.updateAndGet(old -> new TextUpdate(old.revision() + 1, status.get().version(), plan.entries()));
    }

    boolean reloadRequired() { return reloadRequired; }

    /** Resource publication never touches compiler output or the running Java generation. */
    void publishResources(Path web, boolean reload) throws IOException {
        Path root = web.toAbsolutePath().normalize();
        if (Files.isSymbolicLink(root)) throw new IOException("Web source root cannot be a symlink");
        Map<String, byte[]> next = new HashMap<>();
        Set<String> generated = Set.of("/application.js", "/application.js.map", "/jx-vendor.js", "/jx-vendor.js.map");
        Assets previous = published.get();
        for (String name : generated) if (previous.files().containsKey(name)) next.put(name, previous.files().get(name));
        long total = next.values().stream().mapToLong(bytes -> bytes.length).sum();
        try (var walk = Files.walk(root)) {
            var paths = walk.limit(10_001).toList();
            if (paths.size() > 10_000) throw new IOException("Development resources exceed 10,000 entries");
            for (Path path : paths) {
                if (Files.isSymbolicLink(path)) throw new IOException("Web assets cannot be symlinks: " + path);
                if (!Files.isRegularFile(path)) continue;
                String name = "/" + root.relativize(path).toString().replace('\\', '/');
                if (generated.contains(name)) throw new IOException("Reserved generated browser artifact: " + name);
                long size = Files.size(path);
                total += size;
                if (size > MAX_ASSET_BYTES || total > 128L * 1024 * 1024)
                    throw new IOException("Development resource size limit exceeded: " + name);
                next.put(name, Files.readAllBytes(path));
            }
        }
        if (!next.containsKey("/index.html")) throw new IOException("Development resources require index.html");
        if (!reload && !next.keySet().containsAll(previous.files().keySet()))
            throw new IOException("A resource is missing; retaining the last valid resource snapshot");
        installResources(new Assets(Map.copyOf(next), Set.of()));
    }

    private void installResources(Assets snapshot) {
        long revision = status.get().resources() + 1;
        resources.updateAndGet(old -> {
            var versions = new java.util.ArrayList<ResourceVersion>();
            if (!old.isEmpty() && old.getLast().revision() != revision) versions.add(old.getLast());
            versions.add(new ResourceVersion(revision, snapshot));
            return java.util.List.copyOf(versions);
        });
        published.set(snapshot);
    }

    private String statusJson() {
        Status current = status.get();
        return "{\"version\":" + current.version() + ",\"state\":\"" + current.state() + "\",\"session\":\"" + session
                + "\",\"resources\":" + current.resources() + ",\"reload\":" + current.reload()
                + ",\"text\":" + DevProtocol.JSON.toJson(textUpdate.get()) + "}";
    }
    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String host = exchange.getRequestHeaders().getFirst("Host");
            if (!("127.0.0.1:" + port()).equals(host) && !("localhost:" + port()).equals(host)) {
                respond(exchange, 403, "text/plain", "Unexpected development host".getBytes(StandardCharsets.UTF_8)); return;
            }
            if (proxy != null && exchange.getRequestURI().getPath().startsWith("/api/")) {
                proxy.handle(exchange, port()); return;
            }
            if (!exchange.getRequestMethod().equals("GET") && !exchange.getRequestMethod().equals("HEAD")) {
                exchange.getResponseHeaders().set("Allow", "GET, HEAD");
                respond(exchange, 405, "text/plain", new byte[0]); return;
            }
            String requested = exchange.getRequestURI().getPath();
            if (requested.equals("/__jx_dev/events")) { events(exchange); return; }
            if (requested.equals("/__jx_dev/version")) {
                respond(exchange, 200, "application/json", statusJson().getBytes(StandardCharsets.UTF_8)); return;
            }
            if (requested.equals("/__jx_dev/client.js")) {
                respond(exchange, 200, "text/javascript", client.replace("__JX_INITIAL_STATUS__", statusJson()).getBytes(StandardCharsets.UTF_8)); return;
            }
            Path file;
            try { file = assets.resolve(requested.substring(1)).normalize(); }
            catch (RuntimeException ex) { respond(exchange, 400, "text/plain", new byte[0]); return; }
            if (!file.startsWith(assets)) { respond(exchange, 403, "text/plain", new byte[0]); return; }
            Assets current = published.get();
            String name = "/" + assets.relativize(file).toString().replace('\\', '/');
            if (requested.startsWith("/__jx_dev/resources/")) {
                String[] parts = requested.substring("/__jx_dev/resources/".length()).split("/", 2);
                if (parts.length != 2) { respond(exchange, 404, "text/plain", new byte[0]); return; }
                long revision;
                try { revision = Long.parseLong(parts[0]); }
                catch (NumberFormatException invalid) { respond(exchange, 404, "text/plain", new byte[0]); return; }
                var snapshot = resources.get().stream().filter(v -> v.revision() == revision).findFirst();
                if (snapshot.isEmpty()) { respond(exchange, 410, "text/plain", new byte[0]); return; }
                current = snapshot.get().assets();
                name = "/" + parts[1];
            }
            if (current.forbidden().contains(name)) { respond(exchange, 403, "text/plain", new byte[0]); return; }
            if (requested.endsWith("/")) name = name.endsWith("/") ? name + "index.html" : name + "/index.html";
            if (!current.files().containsKey(name) && !file.getFileName().toString().contains(".")) name = "/index.html";
            byte[] bytes = current.files().get(name);
            if (bytes == null) {
                respond(exchange, current.files().isEmpty() ? 503 : 404, "text/html",
                        ("<!doctype html><head>" + script() + "<title>JX development build</title></head><body data-jx-waiting><p>Waiting for a successful JX build. See Maven diagnostics.</p></body>").getBytes(StandardCharsets.UTF_8));
                return;
            }
            String type = contentType(name);
            if (type.equals("text/html")) {
                String html = new String(bytes, StandardCharsets.UTF_8);
                int head = html.toLowerCase(Locale.ROOT).indexOf("<head>");
                int offset = head < 0 ? 0 : head + "<head>".length();
                html = html.substring(0, offset) + script() + html.substring(offset);
                bytes = html.getBytes(StandardCharsets.UTF_8);
            }
            respond(exchange, 200, type, bytes);
        } catch (IOException ex) {
            // A disconnected browser owns its failed exchange; other clients and the watcher continue.
        }
    }
    private String script() {
        return "<script src=\"/__jx_dev/client.js\"></script>"
                + (published.get().files().containsKey("/jx-vendor.js") ? "<script src=\"/jx-vendor.js\"></script>" : "");
    }
    private static String contentType(String file) {
        String name = file.toLowerCase(Locale.ROOT);
        if (name.endsWith(".html")) return "text/html";
        if (name.endsWith(".js") || name.endsWith(".mjs")) return "text/javascript";
        if (name.endsWith(".css")) return "text/css";
        if (name.endsWith(".json") || name.endsWith(".map")) return "application/json";
        if (name.endsWith(".svg")) return "image/svg+xml";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) return "image/jpeg";
        if (name.endsWith(".woff2")) return "font/woff2";
        if (name.endsWith(".wasm")) return "application/wasm";
        return "application/octet-stream";
    }
    private static void respond(HttpExchange exchange, int code, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type + (type.startsWith("text/") || type.equals("application/json") ? "; charset=utf-8" : ""));
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        if (exchange.getRequestMethod().equals("HEAD")) {
            exchange.getResponseHeaders().set("Content-Length", Integer.toString(body.length));
            exchange.sendResponseHeaders(code, -1);
        } else {
            exchange.sendResponseHeaders(code, body.length);
            exchange.getResponseBody().write(body);
        }
    }
    @Override public void close() { closed = true; signal(); server.stop(0); executor.shutdownNow(); if (proxy != null) proxy.close(); }
}
