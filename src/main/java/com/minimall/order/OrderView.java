package com.minimall.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderView(long id, String orderNo, long userId, String status, String statusLabel,
                        BigDecimal totalAmount, int totalQuantity, String receiver, String phone,
                        String address, String remark, LocalDateTime paidAt, LocalDateTime shippedAt,
                        LocalDateTime completedAt, LocalDateTime cancelledAt, LocalDateTime createdAt,
                        List<OrderItemView> items) {

    public static OrderView of(Order order, List<OrderItem> items) {
        List<OrderItemView> itemViews = items.stream().map(OrderItemView::of).toList();
        int totalQuantity = items.stream().mapToInt(OrderItem::quantity).sum();
        return new OrderView(
                order.id(),
                order.orderNo(),
                order.userId(),
                order.status(),
                order.statusEnum().label(),
                order.totalAmount(),
                totalQuantity,
                order.receiver(),
                order.phone(),
                order.address(),
                order.remark(),
                order.paidAt(),
                order.shippedAt(),
                order.completedAt(),
                order.cancelledAt(),
                order.createdAt(),
                itemViews
        );
    }
}
