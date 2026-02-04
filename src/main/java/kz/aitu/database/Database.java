package kz.aitu.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database implements AutoCloseable {
    private static final String URL = "jdbc:postgresql://127.0.0.1:5432/battleship";
    private static final String USER = "postgres";
    private static final String PASSWORD = "postgres";

    private static final Database INSTANCE = loadInstance();

    private final Connection connection;

    private Database() throws SQLException {
        this.connection = DriverManager.getConnection(URL, USER, PASSWORD);
        ensureSchema();
    }

    private static Database loadInstance() {
        try {
            return new Database();
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to initialize database", e);
        }
    }

    public static Database getInstance() {
        return INSTANCE;
    }

    public Connection getConnection() {
        return connection;
    }

    private void ensureSchema() {
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS users (id SERIAL PRIMARY KEY, username TEXT NOT NULL UNIQUE, role TEXT NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT now())");
            statement.execute("CREATE TABLE IF NOT EXISTS game_categories (id SERIAL PRIMARY KEY, name TEXT NOT NULL UNIQUE)");
            statement.execute("CREATE TABLE IF NOT EXISTS games (id SERIAL PRIMARY KEY, started_at TIMESTAMP NOT NULL DEFAULT now(), finished_at TIMESTAMP, winner TEXT)");
            statement.execute("CREATE TABLE IF NOT EXISTS shots (id SERIAL PRIMARY KEY, game_id INTEGER NOT NULL REFERENCES games(id) ON DELETE CASCADE, shooter TEXT NOT NULL, row SMALLINT NOT NULL, col SMALLINT NOT NULL, result TEXT NOT NULL, recorded_at TIMESTAMP NOT NULL DEFAULT now())");

            statement.execute("ALTER TABLE games ADD COLUMN IF NOT EXISTS created_by INTEGER REFERENCES users(id)");
            statement.execute("ALTER TABLE games ADD COLUMN IF NOT EXISTS category_id INTEGER REFERENCES game_categories(id)");
            statement.execute("ALTER TABLE games ADD COLUMN IF NOT EXISTS player_name TEXT");
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to ensure schema", e);
        }
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
