package github.datolato.vinylcrm.delivery.rest;

import github.datolato.vinylcrm.delivery.rest.dto.AuthDtos.CredentialsRequest;
import github.datolato.vinylcrm.delivery.rest.dto.AuthDtos.MeDto;
import github.datolato.vinylcrm.delivery.rest.dto.AuthDtos.TokenResponse;
import github.datolato.vinylcrm.delivery.rest.dto.AuthDtos.UpdateMeRequest;
import github.datolato.vinylcrm.domain.User;
import github.datolato.vinylcrm.security.VinylUserPrincipal;
import github.datolato.vinylcrm.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** POST /api/v1/auth/register, POST /api/v1/auth/login, GET /api/v1/auth/me. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/register")
    public TokenResponse register(@Valid @RequestBody CredentialsRequest req) {
        User user = auth.register(req.username(), req.password());
        return new TokenResponse(auth.issueToken(user), user.getUsername());
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody CredentialsRequest req) {
        User user = auth.login(req.username(), req.password());
        return new TokenResponse(auth.issueToken(user), user.getUsername());
    }

    @GetMapping("/me")
    public MeDto me(@AuthenticationPrincipal VinylUserPrincipal principal) {
        return new MeDto(principal.userId(), principal.username(),
                auth.isPublic(principal.userId()));
    }

    /** PATCH /me {"is_public": true} — переключить публичность своей полки. */
    @PatchMapping("/me")
    public MeDto updateMe(@AuthenticationPrincipal VinylUserPrincipal principal,
                          @Valid @RequestBody UpdateMeRequest req) {
        User user = auth.setPublic(principal.userId(), req.isPublic());
        return new MeDto(user.getId(), user.getUsername(), user.isPublic());
    }
}
