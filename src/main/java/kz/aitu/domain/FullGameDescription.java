package kz.aitu.domain;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class FullGameDescription {
    private final int gameId;
    private final LocalDateTime startedAt;
    private final LocalDateTime finishedAt;
    private final String winner;
    private final User createdBy;
    private final GameCategory category;
    private final List<Shot> shots;

    public FullGameDescription(int gameId,
                               LocalDateTime startedAt,
                               LocalDateTime finishedAt,
                               String winner,
                               User createdBy,
                               GameCategory category,
                               List<Shot> shots) {
        this.gameId = gameId;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.winner = winner;
        this.createdBy = createdBy;
        this.category = category;
        this.shots = shots == null ? List.of() : List.copyOf(shots);
    }

    public int getGameId() {
        return gameId;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public String getWinner() {
        return winner;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public GameCategory getCategory() {
        return category;
    }

    public List<Shot> getShots() {
        return Collections.unmodifiableList(shots);
    }

    public String formatForDisplay() {
        String shotsBlock = shots.isEmpty()
                ? "Нет выстрелов"
                : shots.stream()
                .map(shot -> String.format("#%d %s -> %d,%d (%s)",
                        shot.getId(),
                        shot.getShooter(),
                        shot.getRow(),
                        shot.getCol(),
                        shot.getResult()))
                .collect(Collectors.joining("\n"));

        return String.format(
                "Игра #%d\nСоздатель: %s (%s)\nКатегория: %s\nСтарт: %s\nФиниш: %s\nПобедитель: %s\nВыстрелы:\n%s",
                gameId,
                createdBy == null ? "—" : createdBy.getUsername(),
                createdBy == null ? "—" : createdBy.getRole(),
                category == null ? "—" : category.getName(),
                startedAt,
                finishedAt,
                winner,
                shotsBlock
        );
    }
}
