package com.tagforum.backend.dto;

import java.util.List;

/**
 * 统一分页返回结构 {@code {list, total, page, size}}，见 docs/api-design.md 第 0 节。
 * C 的列表接口和 A 的用户列表都复用它。
 */
public record PageVO<T>(List<T> list, long total, long page, long size) {

    public static <T> PageVO<T> of(List<T> list, long total, long page, long size) {
        return new PageVO<>(list, total, page, size);
    }
}
