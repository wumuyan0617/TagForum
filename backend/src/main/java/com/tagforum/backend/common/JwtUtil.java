package com.tagforum.backend.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 签发与解析。
 *
 * <p>payload 只放 userId（subject）和 role（claim），不放昵称等可变信息。
 * 注意：role / 禁言状态以数据库为准，拦截器每次请求都会回查（见 {@link LoginInterceptor}），
 * 这样管理员改角色、禁言用户后旧 token 立即失效相应权限。
 */
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expireMillis;

    public JwtUtil(@Value("${jwt.secret}") String secret,
                   @Value("${jwt.expire-hours:24}") long expireHours) {
        byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("jwt.secret 至少需要 32 字节（当前 " + bytes.length + "）");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.expireMillis = expireHours * 60L * 60L * 1000L;
    }

    /** 签发 token。 */
    public String createToken(Long userId, String role) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireMillis))
                .signWith(key)
                .compact();
    }

    /** 解析并校验签名/有效期，失败抛 io.jsonwebtoken.JwtException。 */
    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** 取 userId，解析失败抛异常，由调用方处理。 */
    public Long parseUserId(String token) {
        return Long.valueOf(parse(token).getSubject());
    }

    public long getExpireMillis() {
        return expireMillis;
    }
}
