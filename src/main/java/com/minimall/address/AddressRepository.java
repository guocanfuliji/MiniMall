package com.minimall.address;

import com.minimall.common.JdbcSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class AddressRepository {

    private final JdbcTemplate jdbc;

    public AddressRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Address> findByUser(long userId) {
        return jdbc.query("select * from address where user_id = ? order by is_default desc, id desc",
                (rs, rowNum) -> Address.of(rs), userId);
    }

    public Optional<Address> findByIdAndUser(long id, long userId) {
        return jdbc.query("select * from address where id = ? and user_id = ?",
                (rs, rowNum) -> Address.of(rs), id, userId).stream().findFirst();
    }

    public long insert(long userId, String receiver, String phone, String detail, boolean defaulted) {
        return JdbcSupport.insert(jdbc,
                "insert into address(user_id, receiver, phone, detail, is_default, created_at) values (?, ?, ?, ?, ?, ?)",
                userId, receiver, phone, detail, defaulted ? 1 : 0, LocalDateTime.now());
    }

    public int update(long id, long userId, String receiver, String phone, String detail, boolean defaulted) {
        return jdbc.update(
                "update address set receiver = ?, phone = ?, detail = ?, is_default = ? where id = ? and user_id = ?",
                receiver, phone, detail, defaulted ? 1 : 0, id, userId);
    }

    public int delete(long id, long userId) {
        return jdbc.update("delete from address where id = ? and user_id = ?", id, userId);
    }

    public int clearDefault(long userId) {
        return jdbc.update("update address set is_default = 0 where user_id = ?", userId);
    }

    public int markDefault(long id, long userId) {
        return jdbc.update("update address set is_default = 1 where id = ? and user_id = ?", id, userId);
    }
}
