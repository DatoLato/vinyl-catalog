package github.datolato.vinylcrm.service;

import github.datolato.vinylcrm.domain.Event;
import github.datolato.vinylcrm.domain.Release;
import github.datolato.vinylcrm.domain.Subscription;
import github.datolato.vinylcrm.domain.User;
import github.datolato.vinylcrm.repository.EventRepository;
import github.datolato.vinylcrm.repository.SubscriptionRepository;
import github.datolato.vinylcrm.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SocialServiceTest {

    private static final long ME = 1L;

    @Mock SubscriptionRepository subs;
    @Mock EventRepository events;
    @Mock UserRepository users;
    SocialService service;

    @BeforeEach
    void setUp() {
        service = new SocialService(subs, events, users);
    }

    private static User user(long id, String username, boolean isPublic) {
        User u = new User();
        u.setUsername(username);
        u.setPublic(isPublic);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    @Test
    void subscribeSavesAndIsIdempotent() {
        User target = user(2L, "toto_fan", true);
        when(users.findByUsername("toto_fan")).thenReturn(Optional.of(target));
        when(subs.findBySubscriberIdAndTargetId(ME, 2L)).thenReturn(Optional.empty());
        when(subs.save(any(Subscription.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        service.subscribe(ME, "toto_fan");

        verify(subs).save(any(Subscription.class));
    }

    @Test
    void subscribeOnClosedShelfIs404() {
        User target = user(2L, "closed_guy", false);
        when(users.findByUsername("closed_guy")).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> service.subscribe(ME, "closed_guy"))
                .isInstanceOf(Exceptions.NotFound.class);
        verify(subs, never()).save(any(Subscription.class));
    }

    @Test
    void subscribeSelfRejected() {
        User me = user(ME, "me", true);
        when(users.findByUsername("me")).thenReturn(Optional.of(me));

        assertThatThrownBy(() -> service.subscribe(ME, "me"))
                .isInstanceOf(Exceptions.BadRequest.class);
    }

    @Test
    void unsubscribeIsIdempotent() {
        when(users.findByUsername("toto_fan"))
                .thenReturn(Optional.of(user(2L, "toto_fan", true)));

        service.unsubscribe(ME, "toto_fan");

        verify(subs).deleteBySubscriberIdAndTargetId(ME, 2L);
    }

    @Test
    void feedMapsEventsWithReleaseAndUser() {
        User author = user(2L, "toto_fan", true);
        Event event = new Event();
        event.setUser(author);
        event.setType(Event.ADDED);
        event.setDiscogsId(23490593L);
        event.setCreatedAt(Instant.parse("2026-12-21T10:00:00Z"));
        Release release = new Release();
        release.setDiscogsId(23490593L);
        release.setArtist("Toto");
        release.setTitle("Toto IV");
        when(events.feedFor(ME, PageRequest.of(0, 50)))
                .thenReturn(List.<Object[]>of(new Object[]{event, release, author}));

        List<SocialService.FeedItem> feed = service.feed(ME);

        assertThat(feed).hasSize(1);
        SocialService.FeedItem item = feed.get(0);
        assertThat(item.username()).isEqualTo("toto_fan");
        assertThat(item.type()).isEqualTo("ADDED");
        assertThat(item.artist()).isEqualTo("Toto");
        assertThat(item.title()).isEqualTo("Toto IV");
        assertThat(item.createdAt()).isEqualTo(Instant.parse("2026-12-21T10:00:00Z"));
    }
}
