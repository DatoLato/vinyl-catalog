package github.datolato.vinylcrm.repository;

import github.datolato.vinylcrm.domain.Copy;
import github.datolato.vinylcrm.domain.CopyStatus;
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

    /**
     * Единый поиск q: совпадение по артисту ИЛИ названию релиза — регистр
     * не важен, частичное ("toto" найдёт и "Toto", и "Meet Toto Friends").
     */
    @Query("""
           select c from Copy c join fetch c.release r
           where c.user.id = :userId
             and (lower(r.artist) like lower(concat('%', :q, '%'))
                  or lower(r.title) like lower(concat('%', :q, '%')))
           order by c.createdAt desc
           """)
    List<Copy> findAllWithReleaseByUserIdAndQuery(
            @Param("userId") Long userId, @Param("q") String q);

    /**
     * «Хочу»-копия пользователя по релизу: чтобы повторное «хочу» с чужой полки
     * возвращало существующую запись вместо дубликата.
     */
    @Query("""
           select c from Copy c
           where c.user.id = :userId
             and c.release.discogsId = :discogsId
             and c.status = :status
           """)
    Optional<Copy> findByOwnerReleaseAndStatus(@Param("userId") Long userId,
                                               @Param("discogsId") Long discogsId,
                                               @Param("status") CopyStatus status);

    /**
     * Кэш баркодов: если этот баркод уже видел хоть один пользователь,
     * релиз уже в базе — Discogs при добавлении не дёргаем.
     */
    @Query("""
           select c from Copy c join fetch c.release
           where c.barcode = :barcode
           order by c.createdAt desc
           """)
    List<Copy> findAllWithReleaseByBarcode(@Param("barcode") String barcode);

    /**
     * Известные баркоды релиза: если хоть один пользователь сканировал
     * это издание, баркод уже в базе — «хочу» получает его без скана.
     */
    @Query("""
           select c from Copy c
           where c.release.discogsId = :discogsId
             and c.barcode is not null
           order by c.createdAt desc
           """)
    List<Copy> findAllByReleaseDiscogsIdWithBarcode(@Param("discogsId") Long discogsId);

    /**
     * Любая копия релиза у владельца (owned/wanted/for_sale): «хочу» на релиз,
     * который уже есть в коллекции, не должен создавать дубликат.
     */
    @Query("""
           select c from Copy c
           where c.user.id = :userId
             and c.release.discogsId = :discogsId
           order by c.id asc
           """)
    List<Copy> findByOwnerRelease(@Param("userId") Long userId,
                                  @Param("discogsId") Long discogsId);

    /** Существующие копии без владельца переходят первому зарегистрированному. */
    @Modifying
    @Query("update Copy c set c.user = :user where c.user is null")
    int adoptOrphans(@Param("user") User user);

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
