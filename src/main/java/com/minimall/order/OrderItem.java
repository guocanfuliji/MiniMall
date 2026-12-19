package com.minimall.order;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 订单明细：保存下单时的商品名称、图片、单价快照，后续商品改价不影响历史订单。
 */
public record OrderItem(long id, long orderId, long productId, String productName, String productImage,
                        BigDecimal productPrice, int quantity, BigDecimal subtotal) {

    public static OrderItem of(ResultSet rs) throws SQLException {
        return new OrderItem(
                rs.getLong("id"),
                rs.getLong("order_id"),
                rs.getLong("product_id"),
                rs.getString("product_name"),
                rs.getString("product_image"),
                rs.getBigDecimal("product_price"),
                rs.getInt("quantity"),
                rs.getBigDecimal("subtotal")
        );
    }
}
