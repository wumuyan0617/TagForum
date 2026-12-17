package com.tagforum.backend.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 修改资料（PUT /api/users/me）。
 *
 * <p>字段都可选：只传 nickname 就只改昵称；改密码必须同时给 oldPassword 和 newPassword。
 */
public record UpdateProfileReq(

        @Size(min = 1, max = 32, message = "昵称长度需在 1~32 之间")
        String nickname,

        String oldPassword,

        @Size(min = 8, max = 32, message = "新密码长度需在 8~32 之间")
        @Pattern(regexp = "(?sU).*\\S.*", message = "新密码不能全为空白")
        String newPassword
) {
}
