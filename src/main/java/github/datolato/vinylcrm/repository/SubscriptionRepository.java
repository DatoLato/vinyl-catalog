package github.datolato.vinylcrm.repository;

import github.datolato.vinylcrm.domain.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    Optional<Subscription> findBySubscriberIdAndTargetId(Long subscriberId, Long targetId);

    boolean existsBySubscriberIdAndTargetId(Long subscriberId, Long targetId);

    void deleteBySubscriberIdAndTargetId(Long subscriberId, Long targetId);
}
