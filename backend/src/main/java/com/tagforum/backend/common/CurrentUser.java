package com.tagforum.backend.common;

import com.tagforum.backend.entity.User;

/**
 * 当前登录用户上下文（ThreadLocal）。
 *
 * <p>由 {@link LoginInterceptor} 在请求开始时写入、请求结束时清理。
 * Service 层取当前用户统一用这里，不要自己解析 Authorization 头。
 *
 * <pre>{@code
 * Long uid = CurrentUser.id();          // 可能为 null（未登录）
 * User  me  = CurrentUser.get();        // 同上
 * boolean admin = CurrentUser.isAdmin();
 * }</pre>
 */
public final class CurrentUser {

    private static final ThreadLocal<User> HOLDER = new ThreadLocal<>();

    private CurrentUser() {
    }

    public static void set(User user) {
        HOLDER.set(user);
    }

    /** 未登录返回 null。 */
    public static User get() {
        return HOLDER.get();
    }

    /** 未登录返回 null。 */
    public static Long id() {
        User user = HOLDER.get();
        return user == null ? null : user.getId();
    }

    /** 取当前用户 id，未登录直接抛 40101（Service 层防御性调用）。 */
    public static Long requireId() {
        User user = HOLDER.get();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user.getId();
    }

    public static boolean isLogin() {
        return HOLDER.get() != null;
    }

    public static boolean isAdmin() {
        User user = HOLDER.get();
        return user != null && AccountConst.ROLE_ADMIN.equals(user.getRole());
    }

    public static void clear() {
        HOLDER.remove();
    }
}
