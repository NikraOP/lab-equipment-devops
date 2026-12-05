import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public final class Main {
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String json = switch (path) {
                case "/health" -> "{\"status\":\"ok\"}";
                case "/equipment" -> "[{\"id\":1,\"name\":\"Микроскоп\",\"category\":\"Оптика\"}]";
                default -> "{\"error\":\"Not found\"}";
            };
            int status = path.equals("/health") || path.equals("/equipment") ? 200 : 404;
            byte[] data = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(status, data.length);
            try (var out = exchange.getResponseBody()) { out.write(data); }
            System.out.println(exchange.getRequestMethod() + " " + path + " -> " + status);
        });
        server.start();
        System.out.println("Standalone equipment API listening on " + port);
    }
}
