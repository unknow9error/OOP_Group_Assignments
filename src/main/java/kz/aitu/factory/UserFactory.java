package kz.aitu.factory;

import kz.aitu.domain.User;
import kz.aitu.security.Role;
import kz.aitu.validation.Validation;

import java.sql.ResultSet;
import java.sql.SQLException;

public final class UserFactory {
    public User newUser(String username, Role role) {
        String normalized = Validation.requireNonBlank(username, "username");
        if (role == null) {
            throw new IllegalArgumentException("role must be provided");
        }
        return new User(0, normalized, role);
    }

    public User fromResultSet(ResultSet resultSet, String idColumn, String usernameColumn, String roleColumn) throws SQLException {
        int id = resultSet.getInt(idColumn);
        String username = resultSet.getString(usernameColumn);
        Role role = Role.valueOf(resultSet.getString(roleColumn));
        return new User(id, username, role);
    }
}
