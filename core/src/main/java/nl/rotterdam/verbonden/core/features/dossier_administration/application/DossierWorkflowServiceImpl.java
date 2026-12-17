package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.*;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierAdministrationRepository;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierWorkflowHistorieRepository;
import nl.rotterdam.verbonden.core.identity.AuthenticatedUser;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
class DossierWorkflowServiceImpl implements DossierWorkflowService {
    private static final Set<String> DOSSIER_ROLLEN = Set.of(Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER,
            Roles.WERKVERDELER, Roles.PLANNER, Roles.MEDEWERKER);
    private final DossierAdministrationRepository dossiers;
    private final DossierWorkflowHistorieRepository historie;
    private final CurrentUserProvider users;
    private final Clock clock;
    private final EntityManager entityManager;
    private final DossierLijstMapper lijstMapper;

    DossierWorkflowServiceImpl(DossierAdministrationRepository dossiers, DossierWorkflowHistorieRepository historie,
                               CurrentUserProvider users, Clock clock, EntityManager entityManager,
                               DossierLijstMapper lijstMapper) {
        this.dossiers = dossiers;
        this.historie = historie;
        this.users = users;
        this.clock = clock;
        this.entityManager = entityManager;
        this.lijstMapper = lijstMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowDto findWorkflow(UUID id) {
        HuwelijksDossierEntity dossier = dossiers.findByUuid(id)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + id));
        return new WorkflowDto(dossier.getStatus(), dossier.getBehandelaar(), historie.findHistorie(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListDossierDto> search(String zoekterm, AanmaakKanaal kanaal, BehandelaarFilter filter,
                                       String behandelaar, Pageable pageable) {
        return dossiers.search(zoekterm == null ? "" : zoekterm, kanaal, filter.name(), behandelaar, pageable).stream()
                .map(lijstMapper::naarListDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long count(String zoekterm, AanmaakKanaal kanaal, BehandelaarFilter filter, String behandelaar) {
        return dossiers.countByZoekterm(zoekterm == null ? "" : zoekterm, kanaal, filter.name(), behandelaar);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findBehandelaars() {
        return dossiers.findBehandelaars();
    }

    @Override
    @Transactional
    public void wijsToe(List<ToewijzingDto> opdrachten) {
        AuthenticatedUser user = users.getCurrentUser();
        if (user == null || (!isBeheer(user) && !user.hasRole(Roles.WERKVERDELER))) {
            throw new AccessDeniedException("Geen recht om dossiers toe te wijzen");
        }
        String actor = actor(user);
        if (opdrachten == null || opdrachten.isEmpty() || opdrachten.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Geen geldige toewijzingen");
        }
        var ids = new HashSet<UUID>();
        for (ToewijzingDto opdracht : opdrachten) {
            if (opdracht.dossierId() == null || !ids.add(opdracht.dossierId())
                    || opdracht.behandelaar() == null || opdracht.behandelaar().isBlank()
                    || opdracht.behandelaar().length() > 255 || !opdracht.behandelaar().equals(opdracht.behandelaar().trim())) {
                throw new IllegalArgumentException("Ongeldige toewijzing");
            }
        }
        // De vaste lockvolgorde voorkomt deadlocks tussen overlappende batches.
        for (ToewijzingDto opdracht : opdrachten.stream().sorted(Comparator.comparing(ToewijzingDto::dossierId)).toList()) {
            HuwelijksDossierEntity dossier = lock(opdracht.dossierId());
            if (!dossier.getStatus().isActief() || !dossier.getStatus().kanToewijzen()) {
                throw new IllegalStateException("Dossier kan niet worden toegewezen");
            }
            if (!Objects.equals(dossier.getBehandelaar(), opdracht.bevestigdeHuidigeBehandelaar())) {
                throw new IllegalStateException("Bevestiging van de huidige behandelaar ontbreekt of is verouderd");
            }
            dossier.legWorkflowVast(DossierStatus.TOEGEWEZEN, opdracht.behandelaar(), actor, LocalDateTime.now(clock));
        }
    }

    @Override
    @Transactional
    public void wijzigStatus(UUID id, DossierStatus status) {
        AuthenticatedUser user = users.getCurrentUser();
        String actor = actor(user);
        HuwelijksDossierEntity dossier = lock(id);
        if (!isBeheer(user) && (!user.getRoles().stream().anyMatch(DOSSIER_ROLLEN::contains)
                || !actor.equals(dossier.getBehandelaar()))) {
            throw new AccessDeniedException("Geen recht om de status te wijzigen");
        }
        if (!dossier.getStatus().isActief() || status == DossierStatus.TOEGEWEZEN || status == DossierStatus.INGEDIEND
                || !dossier.getStatus().kanOvergaanNaar(status)) {
            throw new IllegalStateException("Ongeldige statusovergang");
        }
        if (status == DossierStatus.GEANNULEERD) {
            dossier.annuleerWorkflow(actor, LocalDateTime.now(clock));
        } else {
            dossier.legWorkflowVast(status, dossier.getBehandelaar(), actor, LocalDateTime.now(clock));
        }
    }

    private HuwelijksDossierEntity lock(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Dossier ontbreekt");
        }
        entityManager.flush();
        HuwelijksDossierEntity dossier = dossiers.findByUuid(id)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + id));
        entityManager.refresh(dossier, LockModeType.PESSIMISTIC_WRITE);
        return dossier;
    }

    private static boolean isBeheer(AuthenticatedUser user) {
        return user.hasRole(Roles.BEHEER) || user.hasRole(Roles.SUPERUSER);
    }

    private static String actor(AuthenticatedUser user) {
        if (user == null || user.getUserId() == null || user.getUserId().isBlank()
                || user.getUserId().length() > 255) {
            throw new AccessDeniedException("Geen geldige gebruiker");
        }
        return user.getUserId();
    }
}
