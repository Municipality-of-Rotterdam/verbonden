package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.features.dossier_audit.repository.DossierAuditRepository;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.persistence.DossierAuditEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

/**
 * Schrijft een regel in het auditlog, als schakel in de hash-keten, namens de ingelogde medewerker. Draait in de
 * transactie van de handeling: mislukt het schrijven, dan mislukt de handeling, en omgekeerd.
 */
@Component
class AuditLogSchrijver {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final DossierAuditRepository dossierAuditRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    AuditLogSchrijver(DossierAuditRepository dossierAuditRepository, CurrentUserProvider currentUserProvider,
                      Clock clock) {
        this.dossierAuditRepository = dossierAuditRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    /**
     * @param dossierId {@code null} als de regel niet over één dossier gaat
     * @param details   wordt als JSON vastgelegd; {@code null} of leeg als de actie geen details heeft
     */
    @Transactional(propagation = Propagation.MANDATORY)
    void schrijf(UUID dossierId, AuditActie actie, Map<String, ?> details) {
        String medewerker = currentUserProvider.getCurrentUser().getUserId();
        String json = details == null || details.isEmpty() ? null : JSON.writeValueAsString(details);
        // Op microseconden, zoals PostgreSQL het opslaat: anders levert het nalezen een andere hash op
        LocalDateTime tijdstip = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
        // Eerst de wijzigingen van de handeling wegschrijven, zodat de transactie geen rijen meer hoeft te
        // vergrendelen terwijl ze de keten vasthoudt: dat voorkomt deadlocks met andere transacties.
        dossierAuditRepository.flush();
        dossierAuditRepository.wachtOpHashKeten();
        String hash = HashKeten.hash(dossierAuditRepository.laatsteHash(), dossierId, medewerker, actie, tijdstip,
                json);
        dossierAuditRepository.save(new DossierAuditEntity(dossierId, medewerker, actie, tijdstip, json, hash));
    }
}
