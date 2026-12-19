package com.minimall.common;

import java.util.List;

/**
 * 分页结果。page 从 1 开始。
 */
public record PageResult<T>(List<T> items, long total, int page, int size, int totalPages) {

    public static <T> PageResult<T> of(List<T> items, long total, int page, int size) {
        int totalPages = size <= 0 ? 0 : (int) ((total + size - 1) / size);
        return new PageResult<>(items, total, page, size, totalPages);
    }
}
