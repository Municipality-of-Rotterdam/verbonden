package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.babs_administration.repository.BabsRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.*;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.DossierRepository;
import nl.rotterdam.verbonden.core.persistence.BabsEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class BabsKeuzeServiceImpl implements BabsKeuzeService {
    private final BabsRepository babsRepository;
    private final DossierRepository dossierRepository;
    private final DossierBabsVergrendeling vergrendeling;

    BabsKeuzeServiceImpl(BabsRepository babsRepository, DossierRepository dossierRepository,
                         DossierBabsVergrendeling vergrendeling) {
        this.babsRepository = babsRepository;
        this.dossierRepository = dossierRepository;
        this.vergrendeling = vergrendeling;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BabsKeuzeDto> vindAlleBabsen() {
        return babsRepository.findAlleKeuzes();
    }

    @Override
    @Transactional(readOnly = true)
    public BabsVoorkeurenDto vindVoorkeuren(UUID dossierId) {
        HuwelijksDossierEntity d = dossier(dossierId);
        List<BabsKeuzeDto> keuzes = new ArrayList<>();
        for (BabsEntity b : new BabsEntity[]{d.getVoorkeurBabs1(), d.getVoorkeurBabs2(), d.getVoorkeurBabs3()}) {
            if (b != null) keuzes.add(keuze(b));
        }
        return new BabsVoorkeurenDto(d.getEigenTrouwambtenaar(), keuzes,
                d.getToegewezenBabs() == null ? null : keuze(d.getToegewezenBabs()), d.isToegewezenEigenTrouwambtenaar(),
                d.getBabsVersie());
    }

    @Override
    @Transactional
    public void wijzigAlsBurger(UUID id, BurgerServiceNummer bsn, ChangeBabsVoorkeurenDto dto) {
        HuwelijksDossierEntity d = dossierVoorWijziging(id);
        if (bsn == null || d.getPartners().stream().noneMatch(p -> bsn.equals(p.getBsn()))) {
            throw new IllegalArgumentException("Geen toegang tot dit dossier");
        }
        if (d.getStatus() != DossierStatus.CONCEPT) {
            throw new DossierNietWijzigbaarException(id, d.getStatus(), DossierStatus.CONCEPT);
        }
        if (dto.eigen() == null || (!dto.eigen() && dto.voorkeuren().isEmpty())) {
            throw new IllegalArgumentException("Kies een eigen trouwambtenaar of minstens één voorkeur");
        }
        wijzig(d, dto);
    }

    @Override
    @Transactional
    public void wijzigAlsMedewerker(UUID id, ChangeBabsVoorkeurenDto dto) {
        wijzig(dossierVoorWijziging(id), dto);
    }

    private void wijzig(HuwelijksDossierEntity d, ChangeBabsVoorkeurenDto dto) {
        if (dto.verwachteVersie() != null && dto.verwachteVersie() != d.getBabsVersie()) {
            throw new org.springframework.dao.OptimisticLockingFailureException("De voorkeuren zijn intussen gewijzigd");
        }
        List<Long> ids = dto.voorkeuren();
        if (d.getCeremonieSoort() != CeremonieSoort.GROOT || ids.size() > 3
                || new HashSet<>(ids).size() != ids.size()
                || (Boolean.TRUE.equals(dto.eigen()) && !ids.isEmpty())
                || (dto.eigen() == null && !ids.isEmpty())) {
            throw new IllegalArgumentException("Ongeldige voorkeuren voor trouwambtenaren");
        }
        List<BabsEntity> babsen = ids.stream().map(this::babs).toList();
        d.wijzigBabsVoorkeuren(dto.eigen(), babsen.size() > 0 ? babsen.get(0) : null,
                babsen.size() > 1 ? babsen.get(1) : null, babsen.size() > 2 ? babsen.get(2) : null);
    }

    @Override
    @Transactional
    public void wijsToe(UUID id, Long babsId, boolean eigen, long verwachteVersie) {
        HuwelijksDossierEntity d = dossierVoorWijziging(id);
        if (verwachteVersie != d.getBabsVersie()) {
            throw new org.springframework.dao.OptimisticLockingFailureException("De toewijzing is intussen gewijzigd");
        }
        if (eigen && (babsId != null || !Boolean.TRUE.equals(d.getEigenTrouwambtenaar()))) {
            throw new IllegalArgumentException("Ongeldige toewijzing");
        }
        d.wijsBabsToe(babsId == null ? null : babs(babsId), eigen);
    }

    private HuwelijksDossierEntity dossier(UUID id) {
        return dossierRepository.findByUuid(id).orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden"));
    }

    private HuwelijksDossierEntity dossierVoorWijziging(UUID id) {
        return vergrendeling.vergrendel(id);
    }

    private BabsEntity babs(long id) {
        return babsRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Trouwambtenaar niet gevonden"));
    }

    private static BabsKeuzeDto keuze(BabsEntity b) {
        return new BabsKeuzeDto(b.getId(), b.getNaam(), b.getFotoUrl());
    }
}
