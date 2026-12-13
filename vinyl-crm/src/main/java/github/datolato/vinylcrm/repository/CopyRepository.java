package github.datolato.vinylcrm.repository;

import github.datolato.vinylcrm.domain.Copy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CopyRepository extends JpaRepository<Copy, Long> {

    @Query("""
           select c from Copy c join fetch c.release
           order by c.createdAt desc
           """)
    List<Copy> findAllWithRelease();

    @Query("""
           select c from Copy c join fetch c.release
           where c.id = :id
           """)
    Optional<Copy> findByIdWithRelease(Long id);

    boolean existsByBarcode(String barcode);

    Optional<Copy> findByBarcode(String barcode);
}

