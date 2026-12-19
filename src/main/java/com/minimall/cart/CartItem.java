package com.minimall.cart;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;

public record CartItem(long id, long userId, long productId, int quantity,
                       LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static CartItem of(ResultSet rs) throws SQLException {
        return new CartItem(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getLong("product_id"),
                rs.getInt("quantity"),
                rs.getObject("created_at", LocalDateTime.class),
                rs.getObject("updated_at", LocalDateTime.class)
        );
    }
}
