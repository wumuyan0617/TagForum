package com.tagforum.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 禁言/解禁请求（POST /api/admin/users/{id}/mute）。
 *
 * @param muted true=禁言，false=解禁
 * @param hours 禁言时长（小时）；不传 = 永久禁言，解禁时忽略
 */
public record MuteReq(

        @NotNull(message = "muted 不能为空")
        Boolean muted,

        @Min(value = 1, message = "禁言时长至少 1 小时")
        Integer hours
) {
}
