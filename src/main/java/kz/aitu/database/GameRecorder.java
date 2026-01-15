package kz.aitu.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class GameRecorder {
    private final Database database;

    public GameRecorder(Database database) {
        this.database = database;
    }

    public int createGame() {
        try (PreparedStatement statement = database.getConnection()
                .prepareStatement("INSERT INTO games DEFAULT VALUES", PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new IllegalStateException("Failed to obtain generated game id");
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to create game record", e);
        }
    }

    public void recordShot(int gameId, String shooter, int row, int col, String result) {
        executeInsert("INSERT INTO shots (game_id, shooter, row, col, result) VALUES (?, ?, ?, ?, ?)", stmt -> {
            stmt.setInt(1, gameId);
            stmt.setString(2, shooter);
            stmt.setInt(3, row);
            stmt.setInt(4, col);
            stmt.setString(5, result);
        });
    }

    public void markFinished(int gameId, String winner) {
        executeInsert("UPDATE games SET finished_at = now(), winner = ? WHERE id = ?", stmt -> {
            stmt.setString(1, winner);
            stmt.setInt(2, gameId);
        });
    }

    private void executeInsert(String sql, StatementConfigurator configurator) {
        try (PreparedStatement statement = database.getConnection().prepareStatement(sql)) {
            configurator.configure(statement);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to persist game data", e);
        }
    }

    @FunctionalInterface
    private interface StatementConfigurator {
        void configure(PreparedStatement statement) throws SQLException;
    }
}
