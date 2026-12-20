package github.datolato.vinylcrm.repository;

import github.datolato.vinylcrm.domain.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    /**
     * Каталог публичных полок для вкладки «Поиск»: имя пользователя и размер
     * коллекции. Пустой q — все открытые полки (крупнейшие сверху);
     * непустой — частичное совпадение по имени без учёта регистра.
     * Возвращает Object[] = [username, copiesCount].
     */
    @Query("""
           select u.username, count(c)
           from User u
           left join Copy c on c.user = u
           where u.isPublic = true
             and lower(u.username) like concat('%', :q, '%')
           group by u.id, u.username
           order by count(c) desc, u.username asc
           """)
    List<Object[]> searchPublic(@Param("q") String q, Pageable pageable);

    /** Тот же каталог, но без полки самого пользователя (запрос с токеном). */
    @Query("""
           select u.username, count(c)
           from User u
           left join Copy c on c.user = u
           where u.isPublic = true
             and lower(u.username) like concat('%', :q, '%')
             and u.username <> :exclude
           group by u.id, u.username
           order by count(c) desc, u.username asc
           """)
    List<Object[]> searchPublicExcluding(@Param("q") String q,
                                         @Param("exclude") String exclude,
                                         Pageable pageable);
}
