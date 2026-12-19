package com.minimall.cart;

import java.math.BigDecimal;

public record CartItemView(long id, long productId, String name, String imageUrl, BigDecimal price,
                           int quantity, BigDecimal subtotal, int stock, boolean onSale) {
}
