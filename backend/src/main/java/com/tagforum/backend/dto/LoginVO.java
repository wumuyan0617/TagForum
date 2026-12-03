package com.tagforum.backend.dto;

/** 登录成功返回（POST /api/auth/login）。 */
public record LoginVO(String token, UserVO user) {
}
