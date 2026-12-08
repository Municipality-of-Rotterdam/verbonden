package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditDetails;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditWijziging;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.HashKetenControle;
import nl.rotterdam.verbonden.core.features.dossier_audit.repository.AuditKetenRegel;
import nl.rotterdam.verbonden.core.features.dossier_audit.repository.DossierAuditRepository;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.persistence.DossierAuditEntity;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class DossierAuditServiceImpl implements DossierAuditService {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int CONTROLE_PER_KEER = 1000;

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
        String medewerker = currentUserProvider.getCurrentUser().getUserId();
        // Op microseconden, zoals PostgreSQL het opslaat: anders levert het nalezen een andere hash op
        LocalDateTime tijdstip = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
        // Eerst de wijzigingen van de handeling wegschrijven, zodat de transactie geen rijen meer hoeft te
        // vergrendelen terwijl ze de keten vasthoudt: dat voorkomt deadlocks met andere transacties.
        dossierAuditRepository.flush();
        dossierAuditRepository.wachtOpHashKeten();
        String hash = HashKeten.hash(dossierAuditRepository.laatsteHash(), dossierId, medewerker, actie, tijdstip,
                details);
        dossierAuditRepository.save(new DossierAuditEntity(dossierId, medewerker, actie, tijdstip, details, hash));
    }

    @Override
    @Transactional(readOnly = true)
    public HashKetenControle controleerHashKeten() {
        long gecontroleerd = 0;
        long zonderHash = 0;
        String vorigeHash = null;
        long naId = 0;
        List<AuditKetenRegel> regels;
        while (!(regels = dossierAuditRepository.volgendeRegels(naId, Limit.of(CONTROLE_PER_KEER))).isEmpty()) {
            for (AuditKetenRegel regel : regels) {
                naId = regel.id();
                if (regel.hash() == null && gecontroleerd == 0) {
                    zonderHash++;
                    continue;
                }
                String verwacht = HashKeten.hash(vorigeHash, regel.dossierUuid(), regel.medewerker(), regel.actie(),
                        regel.tijdstip(), regel.details());
                if (!verwacht.equals(regel.hash())) {
                    return new HashKetenControle(gecontroleerd, zonderHash, vorigeHash, regel.id());
                }
                gecontroleerd++;
                vorigeHash = regel.hash();
            }
        }
        return new HashKetenControle(gecontroleerd, zonderHash, vorigeHash, null);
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
