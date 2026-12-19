package com.minimall.order;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;

public record Order(long id, String orderNo, long userId, String status, BigDecimal totalAmount,
                    String receiver, String phone, String address, String remark,
                    LocalDateTime paidAt, LocalDateTime shippedAt, LocalDateTime completedAt,
                    LocalDateTime cancelledAt, LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static Order of(ResultSet rs) throws SQLException {
        return new Order(
                rs.getLong("id"),
                rs.getString("order_no"),
                rs.getLong("user_id"),
                rs.getString("status"),
                rs.getBigDecimal("total_amount"),
                rs.getString("receiver"),
                rs.getString("phone"),
                rs.getString("address"),
                rs.getString("remark"),
                rs.getObject("paid_at", LocalDateTime.class),
                rs.getObject("shipped_at", LocalDateTime.class),
                rs.getObject("completed_at", LocalDateTime.class),
                rs.getObject("cancelled_at", LocalDateTime.class),
                rs.getObject("created_at", LocalDateTime.class),
                rs.getObject("updated_at", LocalDateTime.class)
        );
    }

    public OrderStatus statusEnum() {
        return OrderStatus.valueOf(status);
    }
}
