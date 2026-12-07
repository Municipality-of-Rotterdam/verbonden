package nl.rotterdam.verbonden.core.features.dossier_audit.repository;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.persistence.DossierAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DossierAuditRepository extends JpaRepository<DossierAuditEntity, Long> {

    List<DossierAuditEntity> findByDossierUuidAndActie(UUID dossierUuid, AuditActie actie);
}
