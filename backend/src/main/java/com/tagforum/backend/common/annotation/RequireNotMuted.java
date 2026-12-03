package com.tagforum.backend.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注"写操作"接口：需要登录且不在禁言期，被禁言返回 40302。
 *
 * <p>发帖（C 负责的 POST /api/posts）也必须加这个注解，
 * 否则被禁言的用户仍然能发帖，管理模块的禁言功能就是摆设。
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireNotMuted {
}
