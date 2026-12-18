package github.datolato.vinylcrm.repository;

import github.datolato.vinylcrm.domain.Copy;
import github.datolato.vinylcrm.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CopyRepository extends JpaRepository<Copy, Long> {

    @Query("""
           select c from Copy c join fetch c.release
           where c.user.id = :userId
           order by c.createdAt desc
           """)
    List<Copy> findAllWithReleaseByUserId(@Param("userId") Long userId);

    @Query("""
           select c from Copy c join fetch c.release r
           where c.user.id = :userId
             and lower(r.artist) like lower(concat('%', :artist, '%'))
           order by c.createdAt desc
           """)
    List<Copy> findAllWithReleaseByUserIdAndArtistLikeIgnoreCase(
            @Param("userId") Long userId, @Param("artist") String artist);

    /** Существующие копии без владельца переходят первому зарегистрированному. */
    @Modifying
    @Query("update Copy c set c.user = :user where c.user is null")
    int adoptOrphans(@Param("user") User user);

    /**
     * Копии, чей кэшированный релиз принадлежит артисту: регистр не важен,
     * совпадение частичное ("toto" найдёт и "Toto", и "Toto & Friends").
     */
    @Query("""
           select c from Copy c join fetch c.release r
           where lower(r.artist) like lower(concat('%', :artist, '%'))
           order by c.createdAt desc
           """)
    List<Copy> findAllWithReleaseByArtistLikeIgnoreCase(String artist);

    @Query("""
           select c from Copy c join fetch c.release
           where c.id = :id
           """)
    Optional<Copy> findByIdWithRelease(Long id);

    /**
     * Детальная загрузка: релиз вместе с трек-листом одним запросом.
     * open-in-view выключен, поэтому вне транзакции ленивую коллекцию треков
     * нельзя трогать — join fetch решает это заранее.
     */
    @Query("""
           select c from Copy c join fetch c.release r left join fetch r.tracks
           where c.id = :id
           """)
    Optional<Copy> findByIdFull(Long id);
}
