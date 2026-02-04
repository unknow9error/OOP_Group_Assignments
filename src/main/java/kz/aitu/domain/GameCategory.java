package kz.aitu.domain;

public final class GameCategory {
    private final int id;
    private final String name;

    public GameCategory(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
