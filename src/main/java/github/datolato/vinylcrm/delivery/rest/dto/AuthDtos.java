package github.datolato.vinylcrm.delivery.rest.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** DTO авторизации: вход, ответ с токеном, профиль. */
public final class AuthDtos {

    private AuthDtos() {}

    public record CredentialsRequest(
            @NotBlank(message = "username обязателен") String username,
            @NotBlank(message = "password обязателен") String password) {}

    public record TokenResponse(String token, String username) {}

    /** snake_case: is_public — как и остальные DTO проекта. */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record MeDto(long id, String username, boolean isPublic) {}

    /** PATCH /me: принимает и camelCase, и snake_case. */
    public record UpdateMeRequest(@NotNull @JsonAlias("is_public") Boolean isPublic) {}
}
