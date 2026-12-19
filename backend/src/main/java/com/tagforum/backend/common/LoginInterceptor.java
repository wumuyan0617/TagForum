package com.tagforum.backend.common;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tagforum.backend.common.annotation.RequireAdmin;
import com.tagforum.backend.common.annotation.RequireLogin;
import com.tagforum.backend.common.annotation.RequireNotMuted;
import com.tagforum.backend.entity.User;
import com.tagforum.backend.mapper.UserMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.lang.annotation.Annotation;

/**
 * 登录 / 角色 / 禁言三合一拦截器。
 *
 * <p>执行顺序：
 * <ol>
 *   <li>有 token 就先解析并把用户放进 {@link CurrentUser}（"可选登录"接口也能拿到当前用户，
 *       例如评论列表要标记"我是否点过赞"）；</li>
 *   <li>接口标了 {@code @RequireLogin/@RequireAdmin/@RequireNotMuted} 但没登录 → 40101；</li>
 *   <li>标了 {@code @RequireAdmin} 但不是管理员 → 40301；</li>
 *   <li>标了 {@code @RequireNotMuted} 且处于禁言期 → 40302。</li>
 * </ol>
 *
 * <p><b>设计决策 D4</b>：每次请求都回查数据库取 role / status，而不是只信 token 里的 role。
 * 代价是每请求多一次主键查询，收益是"管理员改角色或禁言后立即生效"，
 * 演示时不会出现"已经禁言了还能发帖"的翻车。数据量大再改成 token 版本号方案。
 */
@Component
public class LoginInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;

    public LoginInterceptor(JwtUtil jwtUtil, UserMapper userMapper) {
        this.jwtUtil = jwtUtil;
        this.userMapper = userMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        // 防御：Tomcat 复用线程，若上一请求异常退出没清理干净，这里先清一次
        CurrentUser.clear();

        try {
            resolveCurrentUser(request);

            boolean needLogin = has(handlerMethod, RequireLogin.class)
                    || has(handlerMethod, RequireAdmin.class)
                    || has(handlerMethod, RequireNotMuted.class);

            if (needLogin && CurrentUser.get() == null) {
                throw new BizException(ErrorCode.UNAUTHORIZED);
            }
            if (has(handlerMethod, RequireAdmin.class) && !CurrentUser.isAdmin()) {
                throw new BizException(ErrorCode.FORBIDDEN);
            }
            if (has(handlerMethod, RequireNotMuted.class) && CurrentUser.get().isMutedNow()) {
                throw new BizException(ErrorCode.MUTED);
            }
        } catch (RuntimeException e) {
            // preHandle 抛异常时 Spring 不会回调 afterCompletion，这里自己清理，避免身份串到下一个请求
            CurrentUser.clear();
            throw e;
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        CurrentUser.clear();
    }

    private void resolveCurrentUser(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            return;
        }
        try {
            Long userId = jwtUtil.parseUserId(token);
            // 只取鉴权/展示需要的列，不把 password_hash 等敏感字段读进上下文
            User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                    .select(User::getId, User::getUsername, User::getNickname,
                            User::getRole, User::getStatus, User::getMuteUntil)
                    .eq(User::getId, userId));
            if (user != null) {
                CurrentUser.set(user);
            }
        } catch (JwtException | IllegalArgumentException ignored) {
            // token 无效/过期一律当未登录：需要登录的接口后面会抛 40101
        }
    }

    private static boolean has(HandlerMethod handlerMethod, Class<? extends Annotation> type) {
        return AnnotatedElementUtils.hasAnnotation(handlerMethod.getMethod(), type)
                || AnnotatedElementUtils.hasAnnotation(handlerMethod.getBeanType(), type);
    }
}
