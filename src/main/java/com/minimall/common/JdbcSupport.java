package com.minimall.common;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Map;

/**
 * JdbcTemplate 小工具：插入并返回自增主键。
 * 不同数据库驱动返回的生成键列可能不止 id 一列（例如 H2 会附带带默认值的列），这里按列名取 id。
 */
public final class JdbcSupport {

    private JdbcSupport() {
    }

    public static long insert(JdbcTemplate jdbc, String sql, Object... args) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps;
        }, keyHolder);
        Map<String, Object> keys = keyHolder.getKeys();
        if (keys == null || keys.isEmpty()) {
            throw new IllegalStateException("数据库未返回自增主键");
        }
        for (Map.Entry<String, Object> entry : keys.entrySet()) {
            if ("id".equalsIgnoreCase(entry.getKey()) && entry.getValue() instanceof Number number) {
                return number.longValue();
            }
        }
        if (keys.size() == 1) {
            Object only = keys.values().iterator().next();
            if (only instanceof Number number) {
                return number.longValue();
            }
        }
        throw new IllegalStateException("无法从返回键中解析自增主键: " + keys.keySet());
    }
}
