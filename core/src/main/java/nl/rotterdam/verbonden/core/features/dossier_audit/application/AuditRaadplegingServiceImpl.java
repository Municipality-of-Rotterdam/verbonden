package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import jakarta.persistence.criteria.Predicate;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditRegelDto;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditZoekopdracht;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditZoekresultaat;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.HashKetenControle;
import nl.rotterdam.verbonden.core.features.dossier_audit.repository.AuditKetenRegel;
import nl.rotterdam.verbonden.core.features.dossier_audit.repository.DossierAuditRepository;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.persistence.DossierAuditEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
class AuditRaadplegingServiceImpl implements AuditRaadplegingService {

    private static final int CONTROLE_PER_KEER = 1000;

    private final DossierAuditRepository dossierAuditRepository;
    private final AuditLogSchrijver auditLogSchrijver;
    private final CurrentUserProvider currentUserProvider;
    private final DossierAdministrationService dossierAdministrationService;

    AuditRaadplegingServiceImpl(DossierAuditRepository dossierAuditRepository, AuditLogSchrijver auditLogSchrijver,
                                CurrentUserProvider currentUserProvider,
                                DossierAdministrationService dossierAdministrationService) {
        this.dossierAuditRepository = dossierAuditRepository;
        this.auditLogSchrijver = auditLogSchrijver;
        this.currentUserProvider = currentUserProvider;
        this.dossierAdministrationService = dossierAdministrationService;
    }

    @Override
    @Transactional
    public List<AuditDossierDto> zoekDossiers(String zoekterm) {
        controleerRol();
        if (zoekterm == null || zoekterm.isBlank()) {
            return List.of();
        }
        List<AuditDossierDto> dossiers = dossierAdministrationService.search(zoekterm.strip(),
                        PageRequest.of(0, MAX_DOSSIERS, Sort.by(Sort.Direction.DESC, "aangemaaktOp")))
                .stream()
                .map(dossier -> new AuditDossierDto(dossier.dossierId(), dossier.naamPartner1(),
                        dossier.naamPartner2(), dossier.aangemaaktOp(),
                        dossier.status() == null ? "" : dossier.status().getLabel()))
                .toList();
        // Zonder de zoekterm (die kan een BSN zijn); de gevonden dossiers laten zien wie er is opgezocht
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("aantal", dossiers.size());
        details.put("dossiers", dossiers.stream().map(dossier -> dossier.dossierId().toString()).toList());
        auditLogSchrijver.schrijf(null, AuditActie.DOSSIERS_OPGEZOCHT_VOOR_AUDIT, details);
        return dossiers;
    }

    @Override
    @Transactional
    public AuditZoekresultaat zoek(AuditZoekopdracht zoekopdracht) {
        controleerRol();
        Page<DossierAuditEntity> pagina = dossierAuditRepository.findAll(voldoetAan(zoekopdracht),
                PageRequest.of(0, MAX_ZOEKRESULTATEN, Sort.by(Sort.Direction.DESC, "id")));
        List<AuditRegelDto> regels = pagina.stream().map(AuditRaadplegingServiceImpl::alsDto).toList();
        Map<String, Object> details = alsJson(zoekopdracht);
        details.put("aantal", pagina.getTotalElements());
        auditLogSchrijver.schrijf(null, AuditActie.AUDITLOG_DOORZOCHT, details);
        return new AuditZoekresultaat(regels, pagina.getTotalElements());
    }

    @Override
    @Transactional
    public byte[] exporteer(AuditZoekopdracht zoekopdracht) {
        controleerRol();
        List<AuditRegelDto> regels = dossierAuditRepository.findAll(voldoetAan(zoekopdracht),
                        Sort.by(Sort.Direction.ASC, "id"))
                .stream().map(AuditRaadplegingServiceImpl::alsDto).toList();
        Map<String, Object> details = alsJson(zoekopdracht);
        details.put("aantal", regels.size());
        auditLogSchrijver.schrijf(null, AuditActie.AUDITLOG_GEEXPORTEERD, details);
        return AuditCsv.van(regels);
    }

    @Override
    @Transactional
    public HashKetenControle controleerHashKeten(String eerderGenoteerdeHash) {
        controleerRol();
        String eerdereHash = eerderGenoteerdeHash == null || eerderGenoteerdeHash.isBlank()
                ? null : eerderGenoteerdeHash.strip().toLowerCase(Locale.ROOT);
        HashKetenControle controle = rekenNa(eerdereHash);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("gecontroleerd", controle.gecontroleerd());
        details.put("klopt", controle.klopt());
        if (controle.laatsteHash() != null) {
            details.put("laatsteHash", controle.laatsteHash());
        }
        if (controle.eersteAfwijkingId() != null) {
            details.put("eersteAfwijkingId", controle.eersteAfwijkingId());
        }
        if (eerdereHash != null) {
            details.put("eerdereHash", eerdereHash);
            details.put("eerdereHashGevonden", controle.eerdereHashGevonden());
        }
        auditLogSchrijver.schrijf(null, AuditActie.HASHKETEN_GECONTROLEERD, details);
        return controle;
    }

    private HashKetenControle rekenNa(String eerdereHash) {
        long gecontroleerd = 0;
        long zonderHash = 0;
        String vorigeHash = null;
        boolean eerdereHashGevonden = false;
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
                    return new HashKetenControle(gecontroleerd, zonderHash, vorigeHash, regel.id(),
                            eerdereHash == null ? null : eerdereHashGevonden);
                }
                gecontroleerd++;
                vorigeHash = regel.hash();
                eerdereHashGevonden |= vorigeHash.equals(eerdereHash);
            }
        }
        return new HashKetenControle(gecontroleerd, zonderHash, vorigeHash, null,
                eerdereHash == null ? null : eerdereHashGevonden);
    }

    /** Ook hier en niet alleen in de schermen: de service is ook buiten de schermen om aan te roepen. */
    private void controleerRol() {
        if (!currentUserProvider.getCurrentUser().hasRole(Roles.AUDIT)) {
            throw new AccessDeniedException("Alleen de rol " + Roles.AUDIT + " mag het auditlog raadplegen");
        }
    }

    private static Specification<DossierAuditEntity> voldoetAan(AuditZoekopdracht zoekopdracht) {
        return (regel, query, cb) -> {
            List<Predicate> voorwaarden = new ArrayList<>();
            if (zoekopdracht.dossierId() != null) {
                voorwaarden.add(cb.equal(regel.get("dossierUuid"), zoekopdracht.dossierId()));
            }
            if (zoekopdracht.medewerker() != null) {
                voorwaarden.add(cb.equal(regel.get("medewerker"), zoekopdracht.medewerker()));
            }
            if (zoekopdracht.van() != null) {
                voorwaarden.add(cb.greaterThanOrEqualTo(regel.get("tijdstip"), zoekopdracht.van().atStartOfDay()));
            }
            if (zoekopdracht.tot() != null) {
                voorwaarden.add(cb.lessThan(regel.get("tijdstip"), zoekopdracht.tot().plusDays(1).atStartOfDay()));
            }
            return cb.and(voorwaarden.toArray(Predicate[]::new));
        };
    }

    private static AuditRegelDto alsDto(DossierAuditEntity regel) {
        return new AuditRegelDto(regel.getId(), regel.getTijdstip(), regel.getMedewerker(), regel.getActie(),
                regel.getDossierUuid(), regel.getDetails(), regel.getHash());
    }

    /** De zoekcriteria die zijn ingevuld, voor de regel die het zoeken zelf vastlegt. */
    private static Map<String, Object> alsJson(AuditZoekopdracht zoekopdracht) {
        Map<String, Object> criteria = new LinkedHashMap<>();
        if (zoekopdracht.dossierId() != null) {
            criteria.put("dossier", zoekopdracht.dossierId().toString());
        }
        if (zoekopdracht.medewerker() != null) {
            criteria.put("medewerker", zoekopdracht.medewerker());
        }
        if (zoekopdracht.van() != null) {
            criteria.put("van", zoekopdracht.van().toString());
        }
        if (zoekopdracht.tot() != null) {
            criteria.put("tot", zoekopdracht.tot().toString());
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("zoekopdracht", criteria);
        return details;
    }
}
