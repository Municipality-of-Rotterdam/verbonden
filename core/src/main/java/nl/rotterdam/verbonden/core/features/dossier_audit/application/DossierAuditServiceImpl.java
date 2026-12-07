package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditDetails;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditWijziging;
import nl.rotterdam.verbonden.core.features.dossier_audit.repository.DossierAuditRepository;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.persistence.DossierAuditEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
class DossierAuditServiceImpl implements DossierAuditService {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final DossierAuditRepository dossierAuditRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    DossierAuditServiceImpl(DossierAuditRepository dossierAuditRepository, CurrentUserProvider currentUserProvider,
                            Clock clock) {
        this.dossierAuditRepository = dossierAuditRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registreer(UUID dossierId, AuditActie actie) {
        sla(dossierId, actie, null);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registreer(UUID dossierId, AuditActie actie, AuditDetails details) {
        sla(dossierId, actie, JSON.writeValueAsString(alsJson(details)));
    }

    private void sla(UUID dossierId, AuditActie actie, String details) {
        dossierAuditRepository.save(new DossierAuditEntity(dossierId,
                currentUserProvider.getCurrentUser().getUserId(), actie, LocalDateTime.now(clock), details));
    }

    /** Zonder lege velden, zodat alleen in de JSON staat wat er is. */
    private static Map<String, Object> alsJson(AuditDetails details) {
        Map<String, Object> json = new LinkedHashMap<>();
        if (details.id() != null) {
            json.put("id", details.id());
        }
        if (!details.wijzigingen().isEmpty()) {
            json.put("wijzigingen", details.wijzigingen().stream().map(DossierAuditServiceImpl::alsJson).toList());
        }
        return json;
    }

    private static Map<String, Object> alsJson(AuditWijziging wijziging) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("veld", wijziging.veld());
        if (wijziging.oud() != null) {
            json.put("oud", wijziging.oud());
        }
        if (wijziging.nieuw() != null) {
            json.put("nieuw", wijziging.nieuw());
        }
        return json;
    }
}
