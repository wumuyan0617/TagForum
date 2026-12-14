package com.tagforum.backend.dto;

import jakarta.validation.constraints.NotBlank;

/** 登录请求（POST /api/auth/login）。 */
public record LoginReq(

        @NotBlank(message = "用户名不能为空")
        String username,

        @NotBlank(message = "密码不能为空")
        String password
) {
}
