package github.datolato.vinylcrm.delivery.rest;

import github.datolato.vinylcrm.security.VinylUserPrincipal;
import github.datolato.vinylcrm.service.SocialService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Подписки и персональная лента. Всё под токеном: соцдействия — личные. */
@RestController
public class SocialController {

    private final SocialService social;

    public SocialController(SocialService social) {
        this.social = social;
    }

    /** POST /api/v1/users/{username}/subscribe — подписаться на открытую полку. */
    @PostMapping("/api/v1/users/{username}/subscribe")
    public ResponseEntity<Void> subscribe(@AuthenticationPrincipal VinylUserPrincipal user,
                                          @PathVariable String username) {
        social.subscribe(user.userId(), username);
        return ResponseEntity.created(URI.create("/api/v1/users/" + username + "/subscribed"))
                .build();
    }

    /** DELETE /api/v1/users/{username}/subscribe — отписаться (идемпотентно). */
    @DeleteMapping("/api/v1/users/{username}/subscribe")
    public ResponseEntity<Void> unsubscribe(@AuthenticationPrincipal VinylUserPrincipal user,
                                            @PathVariable String username) {
        social.unsubscribe(user.userId(), username);
        return ResponseEntity.noContent().build();
    }

    /** GET /api/v1/users/{username}/subscribed — подписан ли текущий пользователь. */
    @GetMapping("/api/v1/users/{username}/subscribed")
    public Map<String, Boolean> subscribed(@AuthenticationPrincipal VinylUserPrincipal user,
                                           @PathVariable String username) {
        return Map.of("subscribed", social.isSubscribed(user.userId(), username));
    }

    /** GET /api/v1/feed — персональная лента по подпискам (последние 50). */
    @GetMapping("/api/v1/feed")
    public List<FeedItemDto> feed(@AuthenticationPrincipal VinylUserPrincipal user) {
        return social.feed(user.userId()).stream()
                .map(i -> new FeedItemDto(i.username(), i.type(), i.discogsId(),
                        i.artist(), i.title(), i.coverThumbUrl(), i.createdAt()))
                .toList();
    }

    public record FeedItemDto(String username, String type, long discogsId,
                              String artist, String title, String coverThumbUrl,
                              Instant createdAt) {}
}
