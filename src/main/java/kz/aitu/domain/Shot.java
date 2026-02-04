package kz.aitu.domain;

import java.time.LocalDateTime;

public final class Shot {
    private final int id;
    private final String shooter;
    private final int row;
    private final int col;
    private final String result;
    private final LocalDateTime recordedAt;

    public Shot(int id, String shooter, int row, int col, String result, LocalDateTime recordedAt) {
        this.id = id;
        this.shooter = shooter;
        this.row = row;
        this.col = col;
        this.result = result;
        this.recordedAt = recordedAt;
    }

    public int getId() {
        return id;
    }

    public String getShooter() {
        return shooter;
    }

    public int getRow() {
        return row;
    }

    public int getCol() {
        return col;
    }

    public String getResult() {
        return result;
    }

    public LocalDateTime getRecordedAt() {
        return recordedAt;
    }
}
