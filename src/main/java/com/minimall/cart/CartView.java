package com.minimall.cart;

import java.math.BigDecimal;
import java.util.List;

/**
 * 购物车视图。totalAmount 只统计在售商品的小计，下架商品会在结算时被拦截。
 */
public record CartView(List<CartItemView> items, int totalQuantity, BigDecimal totalAmount, int itemCount) {
}
