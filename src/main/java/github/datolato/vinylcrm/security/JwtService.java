package github.datolato.vinylcrm.security;

import github.datolato.vinylcrm.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/**
 * Выпуск и проверка JWT (HS256). Секрет берётся из JWT_SECRET:
 * в бою — случайная строка от 32 байт; дефолт годится только для локальной
 * разработки (при старте с дефолтом в лог пишется предупреждение).
 */
@Service
public class JwtService {

    /** Дефолт виден в логах и хватает только для локальной разработки. */
    static final String DEV_SECRET =
            "dev-only-insecure-secret-change-me-0123456789abcdef";
    public static final String DEV_SECRET_WARNING =
            "JWT_SECRET не задан — используется небезопасный dev-секрет. "
                    + "Токены переживут пересборку контейнера, но не защиту.";

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey key;
    private final long ttlSeconds;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.ttl-seconds:604800}") long ttlSeconds) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret: нужно минимум 32 байта");
        }
        if (DEV_SECRET.equals(secret)) {
            log.warn(DEV_SECRET_WARNING);
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.ttlSeconds = ttlSeconds;
    }

    public String issue(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("uid", user.getId())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(key)
                .compact();
    }

    public record AuthenticatedUser(long userId, String username) {}

    /** Бросает JwtException, если токен битый или истёк. */
    public AuthenticatedUser parse(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token).getPayload();
        Number uid = claims.get("uid", Number.class);
        if (uid == null) {
            throw new JwtException("в токене нет uid");
        }
        return new AuthenticatedUser(uid.longValue(), claims.getSubject());
    }
}
