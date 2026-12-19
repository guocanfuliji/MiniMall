package com.minimall.category;

import com.minimall.common.JdbcSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class CategoryRepository {

    private final JdbcTemplate jdbc;

    public CategoryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Category> findAll() {
        return jdbc.query("select * from category order by sort_order asc, id asc", (rs, rowNum) -> Category.of(rs));
    }

    public Optional<Category> findById(long id) {
        return jdbc.query("select * from category where id = ?", (rs, rowNum) -> Category.of(rs), id)
                .stream().findFirst();
    }

    public Optional<Category> findByName(String name) {
        return jdbc.query("select * from category where name = ?", (rs, rowNum) -> Category.of(rs), name)
                .stream().findFirst();
    }

    public long count() {
        Long value = jdbc.queryForObject("select count(1) from category", Long.class);
        return value == null ? 0 : value;
    }

    public long insert(String name, int sortOrder) {
        return JdbcSupport.insert(jdbc,
                "insert into category(name, sort_order, created_at) values (?, ?, ?)",
                name, sortOrder, LocalDateTime.now());
    }

    public int update(long id, String name, int sortOrder) {
        return jdbc.update("update category set name = ?, sort_order = ? where id = ?", name, sortOrder, id);
    }

    public int delete(long id) {
        return jdbc.update("delete from category where id = ?", id);
    }
}
