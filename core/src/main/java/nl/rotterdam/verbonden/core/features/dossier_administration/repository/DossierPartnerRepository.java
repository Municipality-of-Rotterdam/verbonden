package nl.rotterdam.verbonden.core.features.dossier_administration.repository;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerZonderBrpNaam;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossiersPartnerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DossierPartnerRepository extends JpaRepository<HuwelijksDossiersPartnerEntity, Long> {

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerZonderBrpNaam(p.id, p.bsn)
            FROM HuwelijksDossiersPartnerEntity p
            WHERE p.bsn IS NOT NULL AND p.brpNaam IS NULL
            ORDER BY p.id
            """)
    List<PartnerZonderBrpNaam> findPartnersZonderBrpNaam();
}
