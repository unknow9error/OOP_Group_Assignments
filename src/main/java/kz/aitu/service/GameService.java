package kz.aitu.service;

import kz.aitu.domain.FullGameDescription;
import kz.aitu.domain.User;
import kz.aitu.security.AccessManager;
import kz.aitu.security.Role;
import kz.aitu.database.GameRecorder;

public final class GameService {
    private final GameRecorder recorder;
    private final AccessManager accessManager;

    public GameService(GameRecorder recorder, AccessManager accessManager) {
        this.recorder = recorder;
        this.accessManager = accessManager;
    }

    public FullGameDescription getFullGameDescription(int gameId, User user) {
        accessManager.requireRole(user, Role.MANAGER, Role.ADMIN);
        return recorder.getFullGameDescription(gameId);
    }

    public void deleteGame(int gameId, User user) {
        accessManager.requireRole(user, Role.ADMIN);
        recorder.deleteGame(gameId);
    }
}
