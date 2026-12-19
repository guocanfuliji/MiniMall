package com.minimall.cart;

import com.minimall.common.JdbcSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class CartRepository {

    private final JdbcTemplate jdbc;

    public CartRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<CartItemView> listViews(long userId) {
        return jdbc.query(
                "select ci.id, ci.product_id, ci.quantity, p.name, p.image_url, p.price, p.stock, p.status "
                        + "from cart_item ci join product p on ci.product_id = p.id "
                        + "where ci.user_id = ? order by ci.id desc",
                (rs, rowNum) -> {
                    BigDecimal price = rs.getBigDecimal("price");
                    int quantity = rs.getInt("quantity");
                    return new CartItemView(
                            rs.getLong("id"),
                            rs.getLong("product_id"),
                            rs.getString("name"),
                            rs.getString("image_url"),
                            price,
                            quantity,
                            price.multiply(BigDecimal.valueOf(quantity)),
                            rs.getInt("stock"),
                            "ON_SALE".equals(rs.getString("status"))
                    );
                }, userId);
    }

    public List<CartItem> findItemsByUser(long userId) {
        return jdbc.query("select * from cart_item where user_id = ? order by id desc",
                (rs, rowNum) -> CartItem.of(rs), userId);
    }

    public Optional<CartItem> findByUserAndProduct(long userId, long productId) {
        return jdbc.query("select * from cart_item where user_id = ? and product_id = ?",
                (rs, rowNum) -> CartItem.of(rs), userId, productId).stream().findFirst();
    }

    public Optional<CartItem> findByIdAndUser(long id, long userId) {
        return jdbc.query("select * from cart_item where id = ? and user_id = ?",
                (rs, rowNum) -> CartItem.of(rs), id, userId).stream().findFirst();
    }

    public long insert(long userId, long productId, int quantity) {
        LocalDateTime now = LocalDateTime.now();
        return JdbcSupport.insert(jdbc,
                "insert into cart_item(user_id, product_id, quantity, created_at, updated_at) values (?, ?, ?, ?, ?)",
                userId, productId, quantity, now, now);
    }

    public int updateQuantity(long id, int quantity) {
        return jdbc.update("update cart_item set quantity = ?, updated_at = ? where id = ?",
                quantity, LocalDateTime.now(), id);
    }

    public int deleteByIdAndUser(long id, long userId) {
        return jdbc.update("delete from cart_item where id = ? and user_id = ?", id, userId);
    }

    public int deleteByUser(long userId) {
        return jdbc.update("delete from cart_item where user_id = ?", userId);
    }

    public int deleteByProduct(long productId) {
        return jdbc.update("delete from cart_item where product_id = ?", productId);
    }
}
