package com.minimall.user;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;

public record User(long id, String username, String passwordHash, String nickname, String role, LocalDateTime createdAt) {

    public static User of(ResultSet rs) throws SQLException {
        return new User(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("nickname"),
                rs.getString("role"),
                rs.getObject("created_at", LocalDateTime.class)
        );
    }
}
