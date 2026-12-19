package com.minimall.product;

import com.minimall.common.JdbcSupport;
import com.minimall.common.PageResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class ProductRepository {

    private static final String VIEW_SELECT =
            "select p.id, p.category_id, c.name as category_name, p.name, p.subtitle, p.description, "
                    + "p.price, p.stock, p.sales, p.image_url, p.status, p.created_at, p.updated_at "
                    + "from product p left join category c on p.category_id = c.id ";

    private static final String SUMMARY_SELECT =
            "select p.id, p.category_id, c.name as category_name, p.name, p.subtitle, "
                    + "p.price, p.stock, p.sales, p.image_url, p.status "
                    + "from product p left join category c on p.category_id = c.id ";

    private final JdbcTemplate jdbc;

    public ProductRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public PageResult<ProductSummary> search(String keyword, Long categoryId, String status, String sort,
                                             int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 50);

        StringBuilder where = new StringBuilder(" where 1 = 1");
        List<Object> args = new ArrayList<>();
        if (status != null) {
            where.append(" and p.status = ?");
            args.add(status);
        }
        if (categoryId != null) {
            where.append(" and p.category_id = ?");
            args.add(categoryId);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" and (p.name like ? or p.subtitle like ?)");
            String pattern = "%" + keyword.trim() + "%";
            args.add(pattern);
            args.add(pattern);
        }

        Long total = jdbc.queryForObject("select count(1) from product p " + where, Long.class, args.toArray());
        List<Object> listArgs = new ArrayList<>(args);
        listArgs.add(safeSize);
        listArgs.add((long) (safePage - 1) * safeSize);
        List<ProductSummary> items = jdbc.query(
                SUMMARY_SELECT + where + " order by " + orderBy(sort) + " limit ? offset ?",
                (rs, rowNum) -> ProductSummary.of(rs), listArgs.toArray());
        return PageResult.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    private String orderBy(String sort) {
        if (sort == null) {
            return "p.id desc";
        }
        return switch (sort) {
            case "price_asc" -> "p.price asc, p.id desc";
            case "price_desc" -> "p.price desc, p.id desc";
            case "sales_desc" -> "p.sales desc, p.id desc";
            default -> "p.id desc";
        };
    }

    public Optional<ProductView> findView(long id) {
        return jdbc.query(VIEW_SELECT + " where p.id = ?", (rs, rowNum) -> ProductView.of(rs), id)
                .stream().findFirst();
    }

    public Optional<Product> findById(long id) {
        return jdbc.query("select * from product where id = ?", (rs, rowNum) -> Product.of(rs), id)
                .stream().findFirst();
    }

    public long countByCategory(long categoryId) {
        Long value = jdbc.queryForObject("select count(1) from product where category_id = ?", Long.class, categoryId);
        return value == null ? 0 : value;
    }

    public long count() {
        Long value = jdbc.queryForObject("select count(1) from product", Long.class);
        return value == null ? 0 : value;
    }

    public long insert(long categoryId, String name, String subtitle, String description, BigDecimal price,
                       int stock, String imageUrl, String status) {
        LocalDateTime now = LocalDateTime.now();
        return JdbcSupport.insert(jdbc,
                "insert into product(category_id, name, subtitle, description, price, stock, sales, image_url, status, created_at, updated_at) "
                        + "values (?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?)",
                categoryId, name, subtitle, description, price, stock, imageUrl, status, now, now);
    }

    public int update(long id, long categoryId, String name, String subtitle, String description,
                      BigDecimal price, int stock, String imageUrl) {
        return jdbc.update(
                "update product set category_id = ?, name = ?, subtitle = ?, description = ?, price = ?, stock = ?, "
                        + "image_url = ?, updated_at = ? where id = ?",
                categoryId, name, subtitle, description, price, stock, imageUrl, LocalDateTime.now(), id);
    }

    public int updateStatus(long id, String status) {
        return jdbc.update("update product set status = ?, updated_at = ? where id = ?",
                status, LocalDateTime.now(), id);
    }

    public int delete(long id) {
        return jdbc.update("delete from product where id = ?", id);
    }

    /**
     * 原子扣减库存：仅当商品在售且库存充足时才会更新成功，是防超卖的关键。
     */
    public int deductStock(long productId, int quantity) {
        return jdbc.update(
                "update product set stock = stock - ?, updated_at = ? where id = ? and status = 'ON_SALE' and stock >= ?",
                quantity, LocalDateTime.now(), productId, quantity);
    }

    public int restoreStock(long productId, int quantity) {
        return jdbc.update("update product set stock = stock + ?, updated_at = ? where id = ?",
                quantity, LocalDateTime.now(), productId);
    }

    public int increaseSales(long productId, int quantity) {
        return jdbc.update("update product set sales = sales + ? where id = ?", quantity, productId);
    }
}
