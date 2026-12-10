package nl.rotterdam.verbonden.core.features.marriage_type_administration.repository;

import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto;
import nl.rotterdam.verbonden.core.persistence.MarriageTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface MarriageTypeRepository extends JpaRepository<MarriageTypeEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MarriageTypeEntity m WHERE m.id = :id")
    Optional<MarriageTypeEntity> findByIdForUpdate(long id);

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto(
                m.id, m.soort, m.titel, m.prijs, l.naam, m.active)
            FROM MarriageTypeEntity m
            LEFT JOIN m.location mtl
            LEFT JOIN mtl.locatie l
            ORDER BY m.prijs ASC, m.titel ASC
            """)
    List<ListMarriageTypeDto> findAllProjected();
}
