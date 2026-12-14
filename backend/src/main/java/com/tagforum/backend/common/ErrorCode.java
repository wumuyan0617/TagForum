package com.tagforum.backend.common;

/**
 * 全站错误码。对照 docs/api-design.md 第 0 节，改动需同步文档。
 */
public enum ErrorCode {

    OK(0, "ok"),
    BAD_REQUEST(40001, "参数校验失败"),
    UNAUTHORIZED(40101, "未登录或登录已过期"),
    FORBIDDEN(40301, "无权限操作"),
    MUTED(40302, "账号已被禁言"),
    NOT_FOUND(40401, "资源不存在"),
    SERVER_ERROR(50000, "服务端内部错误");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
