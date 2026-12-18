package github.datolato.vinylcrm.security;

/** Principal в SecurityContext: держит id и username пользователя. */
public record VinylUserPrincipal(long userId, String username) {}
