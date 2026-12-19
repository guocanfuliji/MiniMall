package com.minimall.user;

import com.minimall.common.JdbcSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<User> findByUsername(String username) {
        return jdbc.query("select * from users where username = ?", (rs, rowNum) -> User.of(rs), username)
                .stream().findFirst();
    }

    public Optional<User> findById(long id) {
        return jdbc.query("select * from users where id = ?", (rs, rowNum) -> User.of(rs), id)
                .stream().findFirst();
    }

    public long count() {
        Long value = jdbc.queryForObject("select count(1) from users", Long.class);
        return value == null ? 0 : value;
    }

    public long insert(String username, String passwordHash, String nickname, String role, LocalDateTime createdAt) {
        return JdbcSupport.insert(jdbc,
                "insert into users(username, password_hash, nickname, role, created_at) values (?, ?, ?, ?, ?)",
                username, passwordHash, nickname, role, createdAt);
    }
}
