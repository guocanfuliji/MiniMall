package com.minimall.address;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;

public record Address(long id, long userId, String receiver, String phone, String detail,
                      boolean defaulted, LocalDateTime createdAt) {

    public static Address of(ResultSet rs) throws SQLException {
        return new Address(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getString("receiver"),
                rs.getString("phone"),
                rs.getString("detail"),
                rs.getInt("is_default") == 1,
                rs.getObject("created_at", LocalDateTime.class)
        );
    }
}
