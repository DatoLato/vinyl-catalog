package github.datolato.vinylcrm.repository;

import github.datolato.vinylcrm.domain.Event;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EventRepository extends JpaRepository<Event, Long> {

    /**
     * Персональный фид: события только тех, на кого подписан пользователь.
     * Релиз подтягиваем по discogs_id из общего кэша — там же обложка.
     */
    @Query("""
           select e, r, u from Event e
           join Release r on r.discogsId = e.discogsId
           join User u on u.id = e.user.id
           where e.user.id in
                 (select s.target.id from Subscription s where s.subscriber.id = :userId)
           order by e.createdAt desc
           """)
    List<Object[]> feedFor(@Param("userId") Long userId, Pageable pageable);
}
