package com.hsr.ticket.common;

import java.util.List;

/**
 * 分页结果。
 */
public record PageResult<T>(long total, int page, int size, List<T> records) {

    public static <T> PageResult<T> of(long total, int page, int size, List<T> records) {
        return new PageResult<>(total, page, size, records);
    }

    public static <T> PageResult<T> empty(int page, int size) {
        return new PageResult<>(0, page, size, List.of());
    }
}