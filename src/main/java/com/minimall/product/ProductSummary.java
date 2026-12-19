package com.minimall.product;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 商品列表摘要（不含 description）。
 */
public record ProductSummary(long id, long categoryId, String categoryName, String name, String subtitle,
                             BigDecimal price, int stock, int sales, String imageUrl, String status) {

    public static ProductSummary of(ResultSet rs) throws SQLException {
        return new ProductSummary(
                rs.getLong("id"),
                rs.getLong("category_id"),
                rs.getString("category_name"),
                rs.getString("name"),
                rs.getString("subtitle"),
                rs.getBigDecimal("price"),
                rs.getInt("stock"),
                rs.getInt("sales"),
                rs.getString("image_url"),
                rs.getString("status")
        );
    }
}
