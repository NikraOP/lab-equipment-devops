import com.sun.net.httpserver.HttpExchange;
import common.Db;
import common.Json;
import common.Web;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Map;

public final class Main {
    public static void main(String[] args) throws Exception {
        Db.init("CREATE TABLE IF NOT EXISTS events (id BIGSERIAL PRIMARY KEY, event_type TEXT NOT NULL, detail TEXT NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW())");
        Web.start(Main::handle);
    }

    private static void handle(HttpExchange exchange) throws Exception {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        if (path.equals("/health")) { Web.send(exchange, 200, "{\"status\":\"ok\",\"service\":\"audit\"}"); return; }
        if (path.equals("/events")) {
            if (method.equals("GET")) { list(exchange); return; }
            if (method.equals("POST")) { create(exchange); return; }
            Web.methodNotAllowed(exchange); return;
        }
        Web.send(exchange, 404, "{\"error\":\"Not found\"}");
    }

    private static String row(ResultSet rs) throws Exception {
        return "{\"id\":" + rs.getLong("id") + ",\"type\":" + Json.q(rs.getString("event_type")) +
            ",\"detail\":" + Json.q(rs.getString("detail")) + ",\"createdAt\":" + Json.q(rs.getString("created_at")) + "}";
    }

    private static void list(HttpExchange exchange) throws Exception {
        ArrayList<String> events = new ArrayList<>();
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("SELECT id, event_type, detail, created_at FROM events ORDER BY id"); ResultSet rs = sql.executeQuery()) {
            while (rs.next()) events.add(row(rs));
        }
        Web.send(exchange, 200, "[" + String.join(",", events) + "]");
    }

    private static void create(HttpExchange exchange) throws Exception {
        Map<String, String> body = Json.parse(Web.body(exchange));
        String type = Json.required(body, "type");
        String detail = Json.required(body, "detail");
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("INSERT INTO events(event_type, detail) VALUES (?, ?) RETURNING id, event_type, detail, created_at")) {
            sql.setString(1, type); sql.setString(2, detail);
            try (ResultSet rs = sql.executeQuery()) { rs.next(); Web.send(exchange, 201, row(rs)); }
        }
    }
}
