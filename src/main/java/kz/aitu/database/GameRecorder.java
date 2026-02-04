package kz.aitu.database;

import kz.aitu.domain.FullGameDescription;
import kz.aitu.domain.GameCategory;
import kz.aitu.domain.Shot;
import kz.aitu.domain.User;
import kz.aitu.factory.UserFactory;
import kz.aitu.security.Role;
import kz.aitu.validation.Validation;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class GameRecorder {
    private final Database database;
    private final UserFactory userFactory = new UserFactory();

    public GameRecorder(Database database) {
        this.database = database;
    }

    public int createGame() {
        return createGame(null, null, null);
    }

    public int createGame(Integer createdBy, Integer categoryId, String playerName) {
        if (createdBy != null) {
            Validation.requirePositive(createdBy, "createdBy");
        }
        if (categoryId != null) {
            Validation.requirePositive(categoryId, "categoryId");
        }
        if (playerName != null && playerName.trim().isEmpty()) {
            throw new IllegalArgumentException("playerName must be non-empty");
        }
        try (PreparedStatement statement = database.getConnection()
                .prepareStatement("INSERT INTO games (created_by, category_id, player_name) VALUES (?, ?, ?)", PreparedStatement.RETURN_GENERATED_KEYS)) {
            if (createdBy == null) {
                statement.setNull(1, java.sql.Types.INTEGER);
            } else {
                statement.setInt(1, createdBy);
            }
            if (categoryId == null) {
                statement.setNull(2, java.sql.Types.INTEGER);
            } else {
                statement.setInt(2, categoryId);
            }
            if (playerName == null) {
                statement.setNull(3, java.sql.Types.VARCHAR);
            } else {
                statement.setString(3, playerName.trim());
            }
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

    public PlayerStats loadPlayerStats(String playerName) {
        String normalized = Validation.requireNonBlank(playerName, "playerName");
        String sql = """
                SELECT
                    COUNT(*) AS total_games,
                    SUM(CASE WHEN winner = 'PLAYER' THEN 1 ELSE 0 END) AS wins,
                    SUM(CASE WHEN winner = 'BOT' THEN 1 ELSE 0 END) AS losses
                FROM games
                WHERE player_name = ?
                """;
        try (PreparedStatement statement = database.getConnection().prepareStatement(sql)) {
            statement.setString(1, normalized);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    int total = rs.getInt("total_games");
                    int wins = rs.getInt("wins");
                    int losses = rs.getInt("losses");
                    int points = wins * 3 + Math.max(0, total - wins - losses);
                    return new PlayerStats(normalized, total, wins, losses, points);
                }
            }
            return new PlayerStats(normalized, 0, 0, 0, 0);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load player stats", e);
        }
    }

    public User createOrUpdateUser(String username, Role role) {
        String normalized = Validation.requireNonBlank(username, "username");
        if (role == null) {
            throw new IllegalArgumentException("role must be provided");
        }
        try (PreparedStatement statement = database.getConnection().prepareStatement(
                "INSERT INTO users (username, role) VALUES (?, ?) " +
                        "ON CONFLICT (username) DO UPDATE SET role = EXCLUDED.role " +
                        "RETURNING id, username, role")) {
            statement.setString(1, normalized);
            statement.setString(2, role.name());
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return userFactory.fromResultSet(rs, "id", "username", "role");
                }
            }
            throw new IllegalStateException("Failed to create user");
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to create user", e);
        }
    }

    public GameCategory createOrUpdateCategory(String name) {
        String normalized = Validation.requireNonBlank(name, "category name");
        try (PreparedStatement statement = database.getConnection().prepareStatement(
                "INSERT INTO game_categories (name) VALUES (?) " +
                        "ON CONFLICT (name) DO UPDATE SET name = EXCLUDED.name " +
                        "RETURNING id, name")) {
            statement.setString(1, normalized);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return new GameCategory(rs.getInt("id"), rs.getString("name"));
                }
            }
            throw new IllegalStateException("Failed to create category");
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to create category", e);
        }
    }

    public void recordShot(int gameId, String shooter, int row, int col, String result) {
        Validation.requirePositive(gameId, "gameId");
        Validation.requireNonBlank(shooter, "shooter");
        Validation.requireRange(row, 0, 9, "row");
        Validation.requireRange(col, 0, 9, "col");
        Validation.requireNonBlank(result, "result");
        executeInsert("INSERT INTO shots (game_id, shooter, row, col, result) VALUES (?, ?, ?, ?, ?)", stmt -> {
            stmt.setInt(1, gameId);
            stmt.setString(2, shooter);
            stmt.setInt(3, row);
            stmt.setInt(4, col);
            stmt.setString(5, result);
        });
    }

    public void markFinished(int gameId, String winner) {
        Validation.requirePositive(gameId, "gameId");
        Validation.requireNonBlank(winner, "winner");
        executeInsert("UPDATE games SET finished_at = now(), winner = ? WHERE id = ?", stmt -> {
            stmt.setString(1, winner);
            stmt.setInt(2, gameId);
        });
    }

    public FullGameDescription getFullGameDescription(int gameId) {
        Validation.requirePositive(gameId, "gameId");
        String sql = """
                SELECT g.id AS game_id,
                       g.started_at,
                       g.finished_at,
                       g.winner,
                       u.id AS user_id,
                       u.username,
                       u.role AS user_role,
                       c.id AS category_id,
                       c.name AS category_name,
                       s.id AS shot_id,
                       s.shooter,
                       s.row,
                       s.col,
                       s.result,
                       s.recorded_at
                FROM games g
                LEFT JOIN users u ON g.created_by = u.id
                LEFT JOIN game_categories c ON g.category_id = c.id
                LEFT JOIN shots s ON s.game_id = g.id
                WHERE g.id = ?
                ORDER BY s.id
                """;
        try (PreparedStatement statement = database.getConnection().prepareStatement(sql)) {
            statement.setInt(1, gameId);
            try (ResultSet rs = statement.executeQuery()) {
                User creator = null;
                GameCategory category = null;
                LocalDateTime startedAt = null;
                LocalDateTime finishedAt = null;
                String winner = null;
                List<Shot> shots = new ArrayList<>();

                boolean found = false;
                while (rs.next()) {
                    if (!found) {
                        found = true;
                        startedAt = rs.getObject("started_at", LocalDateTime.class);
                        finishedAt = rs.getObject("finished_at", LocalDateTime.class);
                        winner = rs.getString("winner");

                        int userId = rs.getInt("user_id");
                        if (!rs.wasNull()) {
                            creator = new User(userId, rs.getString("username"), Role.valueOf(rs.getString("user_role")));
                        }

                        int categoryId = rs.getInt("category_id");
                        if (!rs.wasNull()) {
                            category = new GameCategory(categoryId, rs.getString("category_name"));
                        }
                    }

                    int shotId = rs.getInt("shot_id");
                    if (!rs.wasNull()) {
                        shots.add(new Shot(
                                shotId,
                                rs.getString("shooter"),
                                rs.getInt("row"),
                                rs.getInt("col"),
                                rs.getString("result"),
                                rs.getObject("recorded_at", LocalDateTime.class)
                        ));
                    }
                }

                if (!found) {
                    throw new IllegalStateException("Game not found: " + gameId);
                }

                return new FullGameDescription(gameId, startedAt, finishedAt, winner, creator, category, shots);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load full game description", e);
        }
    }

    public void deleteGame(int gameId) {
        Validation.requirePositive(gameId, "gameId");
        executeInsert("DELETE FROM games WHERE id = ?", stmt -> stmt.setInt(1, gameId));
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

    public static final class PlayerStats {
        private final String playerName;
        private final int totalGames;
        private final int wins;
        private final int losses;
        private final int points;

        public PlayerStats(String playerName, int totalGames, int wins, int losses, int points) {
            this.playerName = playerName;
            this.totalGames = totalGames;
            this.wins = wins;
            this.losses = losses;
            this.points = points;
        }

        public String getPlayerName() {
            return playerName;
        }

        public int getTotalGames() {
            return totalGames;
        }

        public int getWins() {
            return wins;
        }

        public int getLosses() {
            return losses;
        }

        public int getPoints() {
            return points;
        }
    }
}
