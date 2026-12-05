import com.sun.net.httpserver.HttpExchange;
import common.Db;
import common.Json;
import common.Web;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Map;

public final class Main {
    public static void main(String[] args) throws Exception {
        Db.init("CREATE TABLE IF NOT EXISTS equipment (id BIGSERIAL PRIMARY KEY, name TEXT NOT NULL, category TEXT NOT NULL, available BOOLEAN NOT NULL DEFAULT TRUE)");
        Web.start(Main::handle);
    }

    private static void handle(HttpExchange exchange) throws Exception {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        if (path.equals("/health")) { Web.send(exchange, 200, "{\"status\":\"ok\",\"service\":\"equipment\"}"); return; }
        if (path.equals("/equipment")) {
            if (method.equals("GET")) { list(exchange); return; }
            if (method.equals("POST")) { create(exchange); return; }
            Web.methodNotAllowed(exchange); return;
        }
        if (path.matches("/equipment/\\d+")) {
            long id = Json.positiveLong(path.substring("/equipment/".length()));
            switch (method) {
                case "GET" -> get(exchange, id);
                case "PUT" -> update(exchange, id);
                case "DELETE" -> delete(exchange, id);
                default -> Web.methodNotAllowed(exchange);
            }
            return;
        }
        Web.send(exchange, 404, "{\"error\":\"Not found\"}");
    }

    private static String row(ResultSet rs) throws Exception {
        return "{\"id\":" + rs.getLong("id") + ",\"name\":" + Json.q(rs.getString("name")) +
            ",\"category\":" + Json.q(rs.getString("category")) + ",\"available\":" + rs.getBoolean("available") + "}";
    }

    private static void list(HttpExchange exchange) throws Exception {
        String cached = Cache.get("equipment:all");
        if (cached != null) { Web.send(exchange, 200, cached); return; }
        ArrayList<String> items = new ArrayList<>();
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("SELECT id, name, category, available FROM equipment ORDER BY id"); ResultSet rs = sql.executeQuery()) {
            while (rs.next()) items.add(row(rs));
        }
        String json = "[" + String.join(",", items) + "]";
        Cache.set("equipment:all", json);
        Web.send(exchange, 200, json);
    }

    private static void get(HttpExchange exchange, long id) throws Exception {
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("SELECT id, name, category, available FROM equipment WHERE id=?")) {
            sql.setLong(1, id);
            try (ResultSet rs = sql.executeQuery()) {
                if (!rs.next()) { Web.send(exchange, 404, "{\"error\":\"Equipment not found\"}"); return; }
                Web.send(exchange, 200, row(rs));
            }
        }
    }

    private static void create(HttpExchange exchange) throws Exception {
        Map<String, String> body = Json.parse(Web.body(exchange));
        String name = Json.required(body, "name");
        String category = Json.required(body, "category");
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("INSERT INTO equipment(name, category) VALUES (?, ?) RETURNING id, name, category, available")) {
            sql.setString(1, name);
            sql.setString(2, category);
            try (ResultSet rs = sql.executeQuery()) { rs.next(); Cache.delete("equipment:all"); Web.send(exchange, 201, row(rs)); }
        }
    }

    private static void update(HttpExchange exchange, long id) throws Exception {
        Map<String, String> body = Json.parse(Web.body(exchange));
        String name = Json.required(body, "name");
        String category = Json.required(body, "category");
        boolean available = Boolean.parseBoolean(body.getOrDefault("available", "true"));
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("UPDATE equipment SET name=?, category=?, available=? WHERE id=? RETURNING id, name, category, available")) {
            sql.setString(1, name); sql.setString(2, category); sql.setBoolean(3, available); sql.setLong(4, id);
            try (ResultSet rs = sql.executeQuery()) {
                if (!rs.next()) { Web.send(exchange, 404, "{\"error\":\"Equipment not found\"}"); return; }
                Cache.delete("equipment:all");
                Web.send(exchange, 200, row(rs));
            }
        }
    }

    private static void delete(HttpExchange exchange, long id) throws Exception {
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("DELETE FROM equipment WHERE id=?")) {
            sql.setLong(1, id);
            if (sql.executeUpdate() == 0) { Web.send(exchange, 404, "{\"error\":\"Equipment not found\"}"); return; }
            Cache.delete("equipment:all");
            Web.send(exchange, 200, "{\"deleted\":" + id + "}");
        }
    }

    private static final class Cache {
        private static final String HOST = System.getenv().getOrDefault("CACHE_HOST", "redis");
        private static String line(BufferedInputStream in) throws IOException {
            StringBuilder result = new StringBuilder();
            int current;
            while ((current = in.read()) != -1) {
                if (current == '\r') { in.read(); break; }
                result.append((char) current);
            }
            return result.toString();
        }
        private static String command(String... args) {
            try (Socket socket = new Socket(HOST, 6379)) {
                socket.setSoTimeout(500);
                var out = socket.getOutputStream();
                StringBuilder request = new StringBuilder("*" + args.length + "\r\n");
                for (String arg : args) {
                    byte[] data = arg.getBytes(StandardCharsets.UTF_8);
                    request.append("$").append(data.length).append("\r\n").append(arg).append("\r\n");
                }
                out.write(request.toString().getBytes(StandardCharsets.UTF_8)); out.flush();
                var in = new BufferedInputStream(socket.getInputStream());
                String header = line(in);
                if (header.equals("$-1")) return null;
                if (header.startsWith("$")) {
                    int size = Integer.parseInt(header.substring(1));
                    return new String(in.readNBytes(size), StandardCharsets.UTF_8);
                }
                return header;
            } catch (Exception error) {
                System.out.println("Redis unavailable; using PostgreSQL: " + error.getMessage());
                return null;
            }
        }
        static String get(String key) { return command("GET", key); }
        static void set(String key, String value) { command("SETEX", key, "30", value); }
        static void delete(String key) { command("DEL", key); }
    }
}
