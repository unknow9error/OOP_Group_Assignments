package kz.aitu.security;

import kz.aitu.domain.User;

import java.util.Arrays;

public final class AccessManager {
    public void requireRole(User user, Role... allowed) {
        if (user == null || user.getRole() == null) {
            throw new AccessDeniedException("Unknown user");
        }
        boolean permitted = Arrays.stream(allowed)
                .anyMatch(role -> role == user.getRole());
        if (!permitted) {
            throw new AccessDeniedException("Access denied for role: " + user.getRole());
        }
    }
}
