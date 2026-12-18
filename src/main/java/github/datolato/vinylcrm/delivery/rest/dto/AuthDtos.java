package github.datolato.vinylcrm.delivery.rest.dto;

import jakarta.validation.constraints.NotBlank;

/** DTO авторизации: вход, ответ с токеном, профиль. */
public final class AuthDtos {

    private AuthDtos() {}

    public record CredentialsRequest(
            @NotBlank(message = "username обязателен") String username,
            @NotBlank(message = "password обязателен") String password) {}

    public record TokenResponse(String token, String username) {}

    public record MeDto(long id, String username) {}
}
