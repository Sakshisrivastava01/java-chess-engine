package web;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Built-in Java HttpServer exposing the Core Java chess engine over a REST JSON API
 * and serving static frontend assets from the web/ directory.
 */
public final class ChessWebServer {
    private static final int DEFAULT_PORT = 8080;

    private final HttpServer server;
    private final ExecutorService executor;
    private final SessionManager sessionManager;
    private final Path webRoot;

    public ChessWebServer(int port) throws IOException {
        this(port, Path.of("web"));
    }

    public ChessWebServer(int port, Path webRoot) throws IOException {
        this.webRoot = webRoot.toAbsolutePath().normalize();
        this.sessionManager = new SessionManager();
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.executor = Executors.newCachedThreadPool();
        this.server.setExecutor(executor);
        this.server.createContext("/api", this::handleApiRequest);
        this.server.createContext("/", this::handleStaticRequest);
    }

    public void start() {
        server.start();
    }

    public void stop(int delaySeconds) {
        server.stop(delaySeconds);
        executor.shutdownNow();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    private void handleApiRequest(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange.getResponseHeaders());
        String method = exchange.getRequestMethod().toUpperCase();
        if ("OPTIONS".equals(method)) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        String path = exchange.getRequestURI().getPath();
        try {
            if ("/api/health".equals(path)) {
                requireMethod(method, "GET");
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("status", "ok");
                body.put("activeSessions", sessionManager.getActiveSessionCount());
                sendJson(exchange, 200, body);
                return;
            }

            if ("/api/game/new".equals(path)) {
                requireMethod(method, "POST");
                Map<String, Object> req = readJsonObject(exchange);
                String difficulty = getString(req, "difficulty");
                GameSession session = sessionManager.createSession(difficulty);
                sendJson(exchange, 201, session.getStateSnapshot());
                return;
            }

            if (path.startsWith("/api/game/")) {
                routeSessionEndpoint(exchange, method, path.substring("/api/game/".length()));
                return;
            }

            sendError(exchange, 404, "Unknown API endpoint: " + path);
        } catch (MethodNotAllowedException ex) {
            sendError(exchange, 405, ex.getMessage());
        } catch (SessionManager.NotFoundException ex) {
            sendError(exchange, 404, ex.getMessage());
        } catch (GameSession.ConflictException ex) {
            sendError(exchange, 409, ex.getMessage());
        } catch (GameSession.BadRequestException | IllegalArgumentException ex) {
            sendError(exchange, 400, ex.getMessage());
        } catch (Exception ex) {
            sendError(exchange, 500, "Internal server error: " + ex.getMessage());
        }
    }

    private void routeSessionEndpoint(HttpExchange exchange, String method, String remainder) throws IOException {
        String[] parts = remainder.split("/");
        if (parts.length == 1 && !parts[0].isEmpty()) {
            requireMethod(method, "DELETE");
            boolean removed = sessionManager.removeSession(parts[0]);
            if (!removed) {
                throw new SessionManager.NotFoundException("Game session not found: " + parts[0]);
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("deleted", true);
            sendJson(exchange, 200, body);
            return;
        }

        if (parts.length != 2 || parts[0].isEmpty()) {
            sendError(exchange, 404, "Unknown game endpoint.");
            return;
        }

        String sessionId = parts[0];
        String action = parts[1];
        GameSession session = sessionManager.getSession(sessionId);

        switch (action) {
            case "state" -> {
                requireMethod(method, "GET");
                sendJson(exchange, 200, session.getStateSnapshot());
            }
            case "move" -> {
                requireMethod(method, "POST");
                Map<String, Object> req = readJsonObject(exchange);
                String uci = getString(req, "uci");
                sendJson(exchange, 200, session.playHumanMove(uci));
            }
            case "ai-move" -> {
                requireMethod(method, "POST");
                sendJson(exchange, 200, session.playAiMove());
            }
            case "undo" -> {
                requireMethod(method, "POST");
                sendJson(exchange, 200, session.undoTurn());
            }
            case "restart" -> {
                requireMethod(method, "POST");
                Map<String, Object> req = readJsonObject(exchange);
                String difficulty = getString(req, "difficulty");
                sendJson(exchange, 200, session.restart(difficulty));
            }
            case "claim-draw" -> {
                requireMethod(method, "POST");
                sendJson(exchange, 200, session.claimDraw());
            }
            case "difficulty" -> {
                requireMethod(method, "POST");
                Map<String, Object> req = readJsonObject(exchange);
                String difficulty = getString(req, "difficulty");
                if (difficulty == null || difficulty.isBlank()) {
                    throw new GameSession.BadRequestException("'difficulty' is required.");
                }
                sendJson(exchange, 200, session.setDifficulty(difficulty));
            }
            default -> sendError(exchange, 404, "Unknown game action: " + action);
        }
    }

    private void handleStaticRequest(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        if (!"GET".equals(method) && !"HEAD".equals(method)) {
            sendError(exchange, 405, "Method not allowed: " + method);
            return;
        }

        String requestPath = exchange.getRequestURI().getPath();
        if ("/".equals(requestPath) || requestPath.isEmpty()) {
            requestPath = "/index.html";
        }

        String relativePath = requestPath.startsWith("/") ? requestPath.substring(1) : requestPath;
        Path resolved = webRoot.resolve(relativePath).normalize();
        if (!resolved.startsWith(webRoot) || !Files.exists(resolved) || Files.isDirectory(resolved)) {
            sendError(exchange, 404, "Resource not found: " + requestPath);
            return;
        }

        byte[] content = Files.readAllBytes(resolved);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", detectContentType(resolved.getFileName().toString()));
        headers.set("Cache-Control", "no-store");

        if ("HEAD".equals(method)) {
            exchange.sendResponseHeaders(200, -1);
        } else {
            exchange.sendResponseHeaders(200, content.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(content);
            }
        }
        exchange.close();
    }

    private static Map<String, Object> readJsonObject(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            byte[] bytes = is.readAllBytes();
            if (bytes.length == 0) {
                return new LinkedHashMap<>();
            }
            String raw = new String(bytes, StandardCharsets.UTF_8);
            return JsonUtil.parseObject(raw);
        }
    }

    private static String getString(Map<String, Object> map, String key) {
        Object val = map.get(key);
        return val == null ? null : String.valueOf(val);
    }

    private static void requireMethod(String actual, String expected) {
        if (!expected.equals(actual)) {
            throw new MethodNotAllowedException("Expected " + expected + " but received " + actual);
        }
    }

    private static void addCorsHeaders(Headers headers) {
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type");
    }

    private static void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        Map<String, Object> err = new LinkedHashMap<>();
        err.put("error", message == null ? "Request failed" : message);
        sendJson(exchange, statusCode, err);
    }

    private static void sendJson(HttpExchange exchange, int statusCode, Object payload) throws IOException {
        byte[] bytes = JsonUtil.stringify(payload).getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=UTF-8");
        headers.set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
        exchange.close();
    }

    private static String detectContentType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".html")) return "text/html; charset=UTF-8";
        if (lower.endsWith(".css")) return "text/css; charset=UTF-8";
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return "application/javascript; charset=UTF-8";
        if (lower.endsWith(".json")) return "application/json; charset=UTF-8";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }

    private static final class MethodNotAllowedException extends RuntimeException {
        MethodNotAllowedException(String message) {
            super(message);
        }
    }

    public static void main(String[] args) throws IOException {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        } else {
            String envPort = System.getenv("PORT");
            if (envPort != null && !envPort.isBlank()) {
                port = Integer.parseInt(envPort);
            }
        }

        ChessWebServer webServer = new ChessWebServer(port);
        webServer.start();
        System.out.println("Java Chess Engine Web Server running at http://localhost:" + webServer.getPort());
    }
}
