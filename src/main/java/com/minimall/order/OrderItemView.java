package com.minimall.order;

import java.math.BigDecimal;

public record OrderItemView(long id, long productId, String productName, String productImage,
                            BigDecimal productPrice, int quantity, BigDecimal subtotal) {

    public static OrderItemView of(OrderItem item) {
        return new OrderItemView(item.id(), item.productId(), item.productName(), item.productImage(),
                item.productPrice(), item.quantity(), item.subtotal());
    }
}
