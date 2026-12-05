package common;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Db {
    private Db() {}

    public static Connection open() throws SQLException {
        return DriverManager.getConnection(
            System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/app"),
            System.getenv().getOrDefault("DB_USER", "postgres"),
            System.getenv().getOrDefault("DB_PASSWORD", "1234")
        );
    }

    public static void init(String ddl) throws Exception {
        for (int attempt = 1; attempt <= 30; attempt++) {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.execute(ddl);
                System.out.println("Database schema ready");
                return;
            } catch (SQLException error) {
                if (attempt == 30) throw error;
                System.out.println("Waiting for PostgreSQL, attempt " + attempt + ": " + error.getMessage());
                Thread.sleep(1000);
            }
        }
    }
}
