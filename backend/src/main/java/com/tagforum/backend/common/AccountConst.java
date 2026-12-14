package com.tagforum.backend.common;

/**
 * 账号相关的固定字面量，避免各处硬编码字符串写错。
 */
public final class AccountConst {

    /** 角色：普通用户 */
    public static final String ROLE_USER = "USER";
    /** 角色：管理员 */
    public static final String ROLE_ADMIN = "ADMIN";

    /** 状态：正常 */
    public static final String STATUS_NORMAL = "NORMAL";
    /** 状态：禁言（是否真的处于禁言以 mute_until 判断，见 User#isMutedNow） */
    public static final String STATUS_MUTED = "MUTED";

    private AccountConst() {
    }
}
