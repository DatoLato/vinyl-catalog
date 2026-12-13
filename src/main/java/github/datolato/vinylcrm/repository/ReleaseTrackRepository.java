package github.datolato.vinylcrm.repository;

import github.datolato.vinylcrm.domain.ReleaseTrack;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReleaseTrackRepository extends JpaRepository<ReleaseTrack, Long> {

    boolean existsByReleaseId(Long releaseId);

    /**
     * Прямая вставка трека мимо каскада Hibernate.
     * ON CONFLICT DO NOTHING делает повторную вставку безопасной: если два
     * одинаковых запроса приходят параллельно (двойная детекция камеры,
     * Enter + клик по кнопке), второй пропускает уже вставленные строки
     * вместо падения с duplicate key.
     *
     * @return число реально вставленных строк (0 — трек уже есть)
     */
    @Modifying
    @Query(value = "INSERT INTO release_tracks (release_id, position, title, duration) "
            + "VALUES (:releaseId, :position, :title, :duration) "
            + "ON CONFLICT (release_id, position) DO NOTHING", nativeQuery = true)
    int insertTrack(@Param("releaseId") Long releaseId,
                    @Param("position") String position,
                    @Param("title") String title,
                    @Param("duration") String duration);
}
