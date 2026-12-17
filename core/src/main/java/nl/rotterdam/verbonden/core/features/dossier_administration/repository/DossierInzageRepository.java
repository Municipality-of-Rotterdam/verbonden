package nl.rotterdam.verbonden.core.features.dossier_administration.repository;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.InzageActie;
import nl.rotterdam.verbonden.core.persistence.DossierInzageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DossierInzageRepository extends JpaRepository<DossierInzageEntity, Long> {

    /** De medewerkers die het dossier inzagen met deze actie, één per inzage. */
    @Query("SELECT i.medewerker FROM DossierInzageEntity i WHERE i.dossierUuid = :dossierUuid AND i.actie = :actie")
    List<String> findMedewerkers(@Param("dossierUuid") UUID dossierUuid, @Param("actie") InzageActie actie);
}
