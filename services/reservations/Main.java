import com.sun.net.httpserver.HttpExchange;
import common.Db;
import common.Json;
import common.Web;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Map;

public final class Main {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private static final String EQUIPMENT = System.getenv().getOrDefault("EQUIPMENT_URL", "http://equipment:8080");
    private static final String AUDIT = System.getenv().getOrDefault("AUDIT_URL", "http://audit:8080");

    public static void main(String[] args) throws Exception {
        Db.init("CREATE TABLE IF NOT EXISTS reservations (id BIGSERIAL PRIMARY KEY, equipment_id BIGINT NOT NULL, borrower TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'active', created_at TIMESTAMPTZ NOT NULL DEFAULT NOW())");
        Web.start(Main::handle);
    }

    private static void handle(HttpExchange exchange) throws Exception {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        if (path.equals("/health")) { Web.send(exchange, 200, "{\"status\":\"ok\",\"service\":\"reservations\"}"); return; }
        if (path.equals("/reservations")) {
            if (method.equals("GET")) { list(exchange); return; }
            if (method.equals("POST")) { create(exchange); return; }
            Web.methodNotAllowed(exchange); return;
        }
        if (path.matches("/reservations/\\d+")) {
            long id = Json.positiveLong(path.substring("/reservations/".length()));
            if (method.equals("GET")) { get(exchange, id); return; }
            if (method.equals("DELETE")) { delete(exchange, id); return; }
            Web.methodNotAllowed(exchange); return;
        }
        Web.send(exchange, 404, "{\"error\":\"Not found\"}");
    }

    private static String row(ResultSet rs) throws Exception {
        return "{\"id\":" + rs.getLong("id") + ",\"equipmentId\":" + rs.getLong("equipment_id") +
            ",\"borrower\":" + Json.q(rs.getString("borrower")) + ",\"status\":" + Json.q(rs.getString("status")) +
            ",\"createdAt\":" + Json.q(rs.getString("created_at")) + "}";
    }

    private static void list(HttpExchange exchange) throws Exception {
        ArrayList<String> rows = new ArrayList<>();
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("SELECT * FROM reservations ORDER BY id"); ResultSet rs = sql.executeQuery()) {
            while (rs.next()) rows.add(row(rs));
        }
        Web.send(exchange, 200, "[" + String.join(",", rows) + "]");
    }

    private static void get(HttpExchange exchange, long id) throws Exception {
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("SELECT * FROM reservations WHERE id=?")) {
            sql.setLong(1, id);
            try (ResultSet rs = sql.executeQuery()) {
                if (!rs.next()) { Web.send(exchange, 404, "{\"error\":\"Reservation not found\"}"); return; }
                Web.send(exchange, 200, row(rs));
            }
        }
    }

    private static void create(HttpExchange exchange) throws Exception {
        Map<String, String> body = Json.parse(Web.body(exchange));
        long equipmentId = Json.positiveLong(Json.required(body, "equipmentId"));
        String borrower = Json.required(body, "borrower");
        HttpRequest check = HttpRequest.newBuilder(URI.create(EQUIPMENT + "/equipment/" + equipmentId)).timeout(Duration.ofSeconds(3)).GET().build();
        HttpResponse<String> found = CLIENT.send(check, HttpResponse.BodyHandlers.ofString());
        if (found.statusCode() != 200) { Web.send(exchange, 400, "{\"error\":\"Equipment does not exist\"}"); return; }
        if ("false".equals(Json.parse(found.body()).get("available"))) { Web.send(exchange, 409, "{\"error\":\"Equipment unavailable\"}"); return; }
        String created;
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("INSERT INTO reservations(equipment_id, borrower) VALUES (?, ?) RETURNING *")) {
            sql.setLong(1, equipmentId); sql.setString(2, borrower);
            try (ResultSet rs = sql.executeQuery()) { rs.next(); created = row(rs); }
        }
        sendAudit("reservation.created", "Equipment " + equipmentId + " reserved by " + borrower);
        Web.send(exchange, 201, created);
    }

    private static void delete(HttpExchange exchange, long id) throws Exception {
        try (Connection db = Db.open(); PreparedStatement sql = db.prepareStatement("DELETE FROM reservations WHERE id=?")) {
            sql.setLong(1, id);
            if (sql.executeUpdate() == 0) { Web.send(exchange, 404, "{\"error\":\"Reservation not found\"}"); return; }
        }
        sendAudit("reservation.deleted", "Reservation " + id + " deleted");
        Web.send(exchange, 200, "{\"deleted\":" + id + "}");
    }

    private static void sendAudit(String type, String detail) {
        try {
            String json = "{\"type\":" + Json.q(type) + ",\"detail\":" + Json.q(detail) + "}";
            HttpRequest request = HttpRequest.newBuilder(URI.create(AUDIT + "/events"))
                .timeout(Duration.ofSeconds(3)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
            HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            System.out.println("Audit service response: " + response.statusCode());
        } catch (Exception error) {
            System.out.println("Audit service unavailable: " + error.getMessage());
        }
    }
}
