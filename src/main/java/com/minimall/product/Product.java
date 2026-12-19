package com.minimall.product;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;

public record Product(long id, long categoryId, String name, String subtitle, String description,
                      BigDecimal price, int stock, int sales, String imageUrl, String status,
                      LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static Product of(ResultSet rs) throws SQLException {
        return new Product(
                rs.getLong("id"),
                rs.getLong("category_id"),
                rs.getString("name"),
                rs.getString("subtitle"),
                rs.getString("description"),
                rs.getBigDecimal("price"),
                rs.getInt("stock"),
                rs.getInt("sales"),
                rs.getString("image_url"),
                rs.getString("status"),
                rs.getObject("created_at", LocalDateTime.class),
                rs.getObject("updated_at", LocalDateTime.class)
        );
    }

    public boolean onSale() {
        return ProductStatus.ON_SALE.name().equals(status);
    }
}
