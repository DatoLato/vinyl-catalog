package github.datolato.vinylcrm.security;

import github.datolato.vinylcrm.repository.UserRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Достаёт Bearer-токен из заголовка, валидирует подпись и срок,
 * кладёт VinylUserPrincipal в SecurityContext. Битый токен = аноним,
 * дальше entry point отдаст 401.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwt;
    private final UserRepository users;

    public JwtAuthFilter(JwtService jwt, UserRepository users) {
        this.jwt = jwt;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            try {
                JwtService.AuthenticatedUser token = jwt.parse(header.substring(7).trim());
                users.findByUsername(token.username())
                        .filter(u -> token.userId() == u.getId())
                        .ifPresent(user -> {
                            var principal = new VinylUserPrincipal(user.getId(), user.getUsername());
                            var authentication = new UsernamePasswordAuthenticationToken(
                                    principal, null, List.of());
                            SecurityContextHolder.getContext().setAuthentication(authentication);
                        });
            } catch (JwtException | IllegalArgumentException ignored) {
                // невалидный/истёкший токен — остаёмся анонимными, 401 отдаст entry point
            }
        }
        chain.doFilter(request, response);
    }
}
