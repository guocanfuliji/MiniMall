package com.minimall.order;

import com.minimall.common.JdbcSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class OrderRepository {

    private final JdbcTemplate jdbc;

    public OrderRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long insertOrder(String orderNo, long userId, String status, BigDecimal totalAmount,
                            String receiver, String phone, String address, String remark, LocalDateTime now) {
        return JdbcSupport.insert(jdbc,
                "insert into orders(order_no, user_id, status, total_amount, receiver, phone, address, remark, created_at, updated_at) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                orderNo, userId, status, totalAmount, receiver, phone, address, remark, now, now);
    }

    public void insertOrderItem(long orderId, long productId, String productName, String productImage,
                                BigDecimal productPrice, int quantity, BigDecimal subtotal) {
        jdbc.update(
                "insert into order_item(order_id, product_id, product_name, product_image, product_price, quantity, subtotal) "
                        + "values (?, ?, ?, ?, ?, ?, ?)",
                orderId, productId, productName, productImage, productPrice, quantity, subtotal);
    }

    public Optional<Order> findById(long id) {
        return jdbc.query("select * from orders where id = ?", (rs, rowNum) -> Order.of(rs), id)
                .stream().findFirst();
    }

    public Optional<Order> findByIdAndUser(long id, long userId) {
        return jdbc.query("select * from orders where id = ? and user_id = ?",
                (rs, rowNum) -> Order.of(rs), id, userId).stream().findFirst();
    }

    /**
     * 以下四个 CAS 状态流转方法都带上前置状态条件，返回受影响行数；0 表示状态已变化。
     */
    public int markPaid(long orderId, long userId, LocalDateTime now) {
        return jdbc.update(
                "update orders set status = 'PAID', paid_at = ?, updated_at = ? "
                        + "where id = ? and user_id = ? and status = 'PENDING_PAYMENT'",
                now, now, orderId, userId);
    }

    public int markCancelled(long orderId, long userId, LocalDateTime now) {
        return jdbc.update(
                "update orders set status = 'CANCELLED', cancelled_at = ?, updated_at = ? "
                        + "where id = ? and user_id = ? and status = 'PENDING_PAYMENT'",
                now, now, orderId, userId);
    }

    public int markShipped(long orderId, LocalDateTime now) {
        return jdbc.update(
                "update orders set status = 'SHIPPED', shipped_at = ?, updated_at = ? "
                        + "where id = ? and status = 'PAID'",
                now, now, orderId);
    }

    public int markCompleted(long orderId, long userId, LocalDateTime now) {
        return jdbc.update(
                "update orders set status = 'COMPLETED', completed_at = ?, updated_at = ? "
                        + "where id = ? and user_id = ? and status = 'SHIPPED'",
                now, now, orderId, userId);
    }

    public long countByUser(long userId, OrderStatus status) {
        Long value = status == null
                ? jdbc.queryForObject("select count(1) from orders where user_id = ?", Long.class, userId)
                : jdbc.queryForObject("select count(1) from orders where user_id = ? and status = ?",
                Long.class, userId, status.name());
        return value == null ? 0 : value;
    }

    public List<Order> pageByUser(long userId, OrderStatus status, int limit, long offset) {
        if (status == null) {
            return jdbc.query("select * from orders where user_id = ? order by id desc limit ? offset ?",
                    (rs, rowNum) -> Order.of(rs), userId, limit, offset);
        }
        return jdbc.query("select * from orders where user_id = ? and status = ? order by id desc limit ? offset ?",
                (rs, rowNum) -> Order.of(rs), userId, status.name(), limit, offset);
    }

    public long countAll(OrderStatus status) {
        Long value = status == null
                ? jdbc.queryForObject("select count(1) from orders", Long.class)
                : jdbc.queryForObject("select count(1) from orders where status = ?", Long.class, status.name());
        return value == null ? 0 : value;
    }

    public List<Order> pageAll(OrderStatus status, int limit, long offset) {
        if (status == null) {
            return jdbc.query("select * from orders order by id desc limit ? offset ?",
                    (rs, rowNum) -> Order.of(rs), limit, offset);
        }
        return jdbc.query("select * from orders where status = ? order by id desc limit ? offset ?",
                (rs, rowNum) -> Order.of(rs), status.name(), limit, offset);
    }

    public List<OrderItem> findItemsByOrderId(long orderId) {
        return jdbc.query("select * from order_item where order_id = ? order by id asc",
                (rs, rowNum) -> OrderItem.of(rs), orderId);
    }

    public List<OrderItem> findItemsByOrderIds(List<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = String.join(", ", Collections.nCopies(orderIds.size(), "?"));
        return jdbc.query("select * from order_item where order_id in (" + placeholders + ") order by id asc",
                (rs, rowNum) -> OrderItem.of(rs), orderIds.toArray());
    }
}
