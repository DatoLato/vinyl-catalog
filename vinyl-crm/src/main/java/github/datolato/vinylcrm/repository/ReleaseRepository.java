package github.datolato.vinylcrm.repository;

import github.datolato.vinylcrm.domain.Release;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReleaseRepository extends JpaRepository<Release, Long> {
    Optional<Release> findByDiscogsId(Long discogsId);
}
