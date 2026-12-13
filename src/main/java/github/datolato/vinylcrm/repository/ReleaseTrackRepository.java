package github.datolato.vinylcrm.repository;

import github.datolato.vinylcrm.domain.ReleaseTrack;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReleaseTrackRepository extends JpaRepository<ReleaseTrack, Long> {
    boolean existsByReleaseId(Long releaseId);
}
