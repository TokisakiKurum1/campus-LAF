package com.campusmarket.security;

import com.campusmarket.entity.AppUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * JWT 签发与校验（HS256）。
 *
 * <p>密钥与有效期只从环境变量读取（{@code JWT_SECRET} / {@code JWT_EXPIRES_MINUTES}），
 * 代码与配置文件里都不允许出现默认密钥；为空或不足 32 字节时在第一次使用即失败，
 * 避免带着弱密钥上线。</p>
 */
@Component
public class JwtService {

    /** HS256 要求密钥至少 256 位，即 32 字节。 */
    private static final int MIN_SECRET_BYTES = 32;

    private final String secret;
    private final long expiresMinutes;

    public JwtService(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.expires-minutes:120}") long expiresMinutes) {
        this.secret = secret;
        this.expiresMinutes = expiresMinutes;
    }

    /** 签发成功的令牌与有效期秒数。 */
    public record IssuedToken(String token, long expiresInSeconds) {
    }

    public IssuedToken issue(AppUser user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(Duration.ofMinutes(expiresMinutes));
        String token = Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("studentNo", user.getStudentNo())
                .claim("role", user.getRole())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey())
                .compact();
        return new IssuedToken(token, Duration.ofMinutes(expiresMinutes).toSeconds());
    }

    /**
     * 解析令牌并返回用户 id。
     *
     * @throws io.jsonwebtoken.ExpiredJwtException 过期
     * @throws io.jsonwebtoken.JwtException        签名不合法、结构损坏等
     */
    public Long parseUserId(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return Long.valueOf(claims.getSubject());
    }

    private SecretKey signingKey() {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET 未配置：请从环境变量注入至少 32 字节的随机串");
        }
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET 过短：当前 " + bytes.length + " 字节，至少需要 " + MIN_SECRET_BYTES + " 字节");
        }
        return Keys.hmacShaKeyFor(bytes);
    }
}
