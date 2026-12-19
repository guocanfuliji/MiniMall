package com.minimall.category;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;

public record Category(long id, String name, int sortOrder, LocalDateTime createdAt) {

    public static Category of(ResultSet rs) throws SQLException {
        return new Category(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getInt("sort_order"),
                rs.getObject("created_at", LocalDateTime.class)
        );
    }
}
