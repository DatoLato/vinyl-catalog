package github.datolato.vinylcrm.service;

import github.datolato.vinylcrm.domain.User;
import github.datolato.vinylcrm.security.JwtService;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET =
            "unit-test-secret-0123456789abcdef0123456789abcdef";

    private JwtService service() {
        return new JwtService(SECRET, 3600);
    }

    private static User user(long id) {
        User u = new User();
        u.setUsername("vinylman");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    @Test
    void issueParseRoundtrip() {
        String token = service().issue(user(7L));
        JwtService.AuthenticatedUser parsed = service().parse(token);
        assertThat(parsed.userId()).isEqualTo(7L);
        assertThat(parsed.username()).isEqualTo("vinylman");
    }

    @Test
    void expiredTokenRejected() {
        String expired = Jwts.builder()
                .subject("vinylman")
                .claim("uid", 7L)
                .issuedAt(Date.from(Instant.now().minusSeconds(7200)))
                .expiration(Date.from(Instant.now().minusSeconds(3600)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
        assertThatThrownBy(() -> service().parse(expired)).isInstanceOf(JwtException.class);
    }

    @Test
    void tamperedTokenRejected() {
        String token = service().issue(user(7L));
        // подпись другим ключом — токен должен не пройти
        SecretKey wrongKey = Keys.hmacShaKeyFor(
                "another-secret-0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> Jwts.parser().verifyWith(wrongKey).build()
                .parseSignedClaims(token).getPayload())
                .isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretRejected() {
        assertThatThrownBy(() -> new JwtService("short", 60))
                .isInstanceOf(IllegalStateException.class);
    }
}
