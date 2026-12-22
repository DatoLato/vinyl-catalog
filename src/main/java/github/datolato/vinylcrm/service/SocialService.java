package github.datolato.vinylcrm.service;

import github.datolato.vinylcrm.domain.Event;
import github.datolato.vinylcrm.domain.Release;
import github.datolato.vinylcrm.domain.Subscription;
import github.datolato.vinylcrm.domain.User;
import github.datolato.vinylcrm.repository.EventRepository;
import github.datolato.vinylcrm.repository.SubscriptionRepository;
import github.datolato.vinylcrm.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Подписки и персональная лента событий. */
@Service
public class SocialService {

    /** Элемент ленты: кто, что и когда. Релиз — из общего кэша. */
    public record FeedItem(String username, String type, long discogsId,
                           String artist, String title, String coverThumbUrl,
                           Instant createdAt) {}

    private final SubscriptionRepository subs;
    private final EventRepository events;
    private final UserRepository users;

    public SocialService(SubscriptionRepository subs, EventRepository events,
                         UserRepository users) {
        this.subs = subs;
        this.events = events;
        this.users = users;
    }

    /** Подписаться можно только на существующего пользователя с открытой полкой. */
    @Transactional
    public Subscription subscribe(Long subscriberId, String targetUsername) {
        if (subscriberId == null) {
            throw new Exceptions.BadRequest("subscribe: требуется авторизация");
        }
        User target = users.findByUsername(targetUsername)
                .orElseThrow(() -> new Exceptions.NotFound(
                        "пользователь не найден: " + targetUsername));
        if (target.getId().equals(subscriberId)) {
            throw new Exceptions.BadRequest("на себя подписаться нельзя");
        }
        if (!target.isPublic()) {
            // Как и с закрытой полкой: не раскрываем существование.
            throw new Exceptions.NotFound("пользователь не найден: " + targetUsername);
        }
        return subs.findBySubscriberIdAndTargetId(subscriberId, target.getId())
                .orElseGet(() -> subs.save(subscription(subscriberId, target)));
    }

    /** Отписка идемпотентна: отсутствуе не ошибка. */
    @Transactional
    public void unsubscribe(Long subscriberId, String targetUsername) {
        if (subscriberId == null) {
            throw new Exceptions.BadRequest("subscribe: требуется авторизация");
        }
        users.findByUsername(targetUsername)
                .ifPresent(target -> subs.deleteBySubscriberIdAndTargetId(
                        subscriberId, target.getId()));
    }

    @Transactional(readOnly = true)
    public boolean isSubscribed(Long subscriberId, String targetUsername) {
        if (subscriberId == null) {
            return false;
        }
        return users.findByUsername(targetUsername)
                .map(target -> subs.existsBySubscriberIdAndTargetId(
                        subscriberId, target.getId()))
                .orElse(false);
    }

    /** Запись события: зовёт CopyService после фактического изменения статуса. */
    @Transactional
    public void record(Long userId, String type, Long discogsId) {
        Event e = new Event();
        e.setType(type);
        e.setDiscogsId(discogsId);
        e.setUser(users.getReferenceById(userId));
        events.save(e);
    }

    /** Персональная лента: последние 50 событий по подпискам. */
    @Transactional(readOnly = true)
    public List<FeedItem> feed(Long userId) {
        if (userId == null) {
            throw new Exceptions.BadRequest("feed: требуется авторизация");
        }
        return events.feedFor(userId, PageRequest.of(0, 50)).stream()
                .map(row -> {
                    Event e = (Event) row[0];
                    Release r = (Release) row[1];
                    User u = (User) row[2];
                    return new FeedItem(u.getUsername(), e.getType(), r.getDiscogsId(),
                            r.getArtist(), r.getTitle(), r.getCoverThumbUrl(),
                            e.getCreatedAt());
                })
                .toList();
    }

    private Subscription subscription(Long subscriberId, User target) {
        Subscription s = new Subscription();
        s.setSubscriber(users.getReferenceById(subscriberId));
        s.setTarget(target);
        return s;
    }
}
