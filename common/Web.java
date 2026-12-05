package common;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public final class Web {
    private Web() {}

    @FunctionalInterface
    public interface Handler { void handle(HttpExchange exchange) throws Exception; }

    public static HttpServer start(Handler handler) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/", exchange -> {
            try {
                handler.handle(exchange);
            } catch (IllegalArgumentException error) {
                send(exchange, 400, "{\"error\":" + Json.q(error.getMessage()) + "}");
            } catch (Exception error) {
                error.printStackTrace();
                send(exchange, 500, "{\"error\":\"Internal server error\"}");
            }
        });
        server.start();
        System.out.println("HTTP server listening on " + port);
        return server;
    }

    public static String body(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readNBytes(65537);
        if (bytes.length > 65536) throw new IllegalArgumentException("Request body too large");
        return new String(bytes, StandardCharsets.UTF_8);
    }

    public static void send(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var stream = exchange.getResponseBody()) { stream.write(bytes); }
        System.out.println(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + " -> " + status);
    }

    public static void methodNotAllowed(HttpExchange exchange) throws IOException {
        send(exchange, 405, "{\"error\":\"Method not allowed\"}");
    }
}
