package me.novaskin;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.MinecraftClient;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;

public class NovaskinMod implements ClientModInitializer {

    private static final int PORT = 22549;
    private static final String ALLOWED_ORIGIN = "https://novaskin.me";
    private HttpServer server;

    // Root of the active resource pack folder
    // e.g. .minecraft/resourcepacks/novaskin/
    private Path packRoot() {
        return MinecraftClient.getInstance()
                .getResourcePackDir()
                .resolve("novaskin");
    }

    @Override
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> startServer());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> stopServer());
    }

    private void startServer() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", PORT), 0);
            server.createContext("/texture", this::handleTexture);
            server.createContext("/reload",  this::handleReload);
            server.setExecutor(null);
            server.start();
            System.out.println("[NovaSkin] Server running on port " + PORT);
        } catch (IOException e) {
            System.err.println("[NovaSkin] Failed to start server: " + e.getMessage());
        }
    }

    private void stopServer() {
        if (server != null) server.stop(0);
    }

    // GET  /texture?path=assets/minecraft/textures/entity/creeper/creeper.png
    // PUT  /texture?path=assets/minecraft/textures/entity/creeper/creeper.png  (body = raw PNG bytes)
    private void handleTexture(HttpExchange ex) throws IOException {
        addCorsHeaders(ex);

        if ("OPTIONS".equals(ex.getRequestMethod())) { // preflight
            ex.sendResponseHeaders(204, -1);
            return;
        }

        String query = ex.getRequestURI().getQuery(); // "path=assets/..."
        if (query == null || !query.startsWith("path=")) {
            respond(ex, 400, "missing path parameter");
            return;
        }

        // Sanitize: prevent path traversal
        String relativePath = query.substring(5);
        Path target = packRoot().resolve(relativePath).normalize();
        if (!target.startsWith(packRoot())) {
            respond(ex, 403, "forbidden");
            return;
        }

        switch (ex.getRequestMethod()) {
            case "GET" -> {
                if (!Files.exists(target)) {
                    respond(ex, 404, "not found");
                    return;
                }
                byte[] bytes = Files.readAllBytes(target);
                ex.getResponseHeaders().set("Content-Type", contentType(relativePath));
                ex.sendResponseHeaders(200, bytes.length);
                ex.getResponseBody().write(bytes);
                ex.getResponseBody().close();
            }
            case "PUT" -> {
                Files.createDirectories(target.getParent());
                try (InputStream in = ex.getRequestBody()) {
                    Files.write(target, in.readAllBytes(), StandardOpenOption.CREATE,
                                                           StandardOpenOption.TRUNCATE_EXISTING);
                }
                respond(ex, 200, "saved");
            }
            default -> respond(ex, 405, "method not allowed");
        }
    }

    // POST /reload  — triggers in-game resource pack reload
    private void handleReload(HttpExchange ex) throws IOException {
        addCorsHeaders(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1);
            return;
        }
        // Must run on the main game thread
        MinecraftClient.getInstance().execute(() ->
            MinecraftClient.getInstance().reloadResources()
        );
        respond(ex, 200, "reloading");
    }

    private void addCorsHeaders(HttpExchange ex) {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin",  ALLOWED_ORIGIN);
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, PUT, POST, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
    }

    private void respond(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes();
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.getResponseBody().close();
    }

    private String contentType(String path) {
        if (path.endsWith(".png"))  return "image/png";
        if (path.endsWith(".json")) return "application/json";
        if (path.endsWith(".ogg"))  return "audio/ogg";
        return "application/octet-stream";
    }
}
