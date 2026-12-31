package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingLooptAlException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveExtrasDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SidebarExtraItemDto;
import nl.rotterdam.verbonden.core.features.location_administration.repository.LocatieRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.ChangeIntakeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierAccessOutcome;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierIngediendEvent;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietCompleetException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietWijzigbaarException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BeschikbareLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.OntbrekendOnderdeel;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.GetuigeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.HuwelijkstypeKeuze;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.InternationaleAkteTarief;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveGetuigenDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveVrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.VrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TrouwboekjeKeuzeDto;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.AfspraakRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.DossierRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.GetuigenRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.IntakeKeuzeRepository;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.repository.MarriageTypeRepository;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.repository.TrouwboekjeRepository;
import nl.rotterdam.verbonden.core.identity.PersonInfo;
import nl.rotterdam.verbonden.core.identity.PersonLookupService;
import nl.rotterdam.verbonden.core.identity.AuthenticatedUser;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.persistence.AfspraakEntity;
import nl.rotterdam.verbonden.core.persistence.GetuigeEntity;
import nl.rotterdam.verbonden.core.persistence.BetaalmutatieEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossiersPartnerEntity;
import nl.rotterdam.verbonden.core.persistence.MarriageTypeEntity;
import nl.rotterdam.verbonden.core.persistence.TrouwlocatieEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Stream;

@Service
class MarriageIntakeServiceImpl implements MarriageIntakeService {

    private static final Logger LOG = LoggerFactory.getLogger(MarriageIntakeServiceImpl.class);

    private final DossierRepository dossierRepository;
    private final LocatieRepository locatieRepository;
    private final MarriageTypeRepository marriageTypeRepository;
    private final AfspraakRepository afspraakRepository;
    private final AfspraakPlanningService afspraakPlanningService;
    private final GetuigenRepository getuigenRepository;
    private final TrouwboekjeRepository trouwboekjeRepository;
    private final IntakeKeuzeRepository intakeKeuzeRepository;
    private final PersonLookupService personLookupService;
    private final Clock clock;
    private final ApplicationEventPublisher eventPublisher;
    private final EntityManager entityManager;
    private final CurrentUserProvider currentUserProvider;
    private final DossiernummerService dossiernummerService;

    MarriageIntakeServiceImpl(DossierRepository dossierRepository,
                              LocatieRepository locatieRepository,
                              MarriageTypeRepository marriageTypeRepository,
                              AfspraakRepository afspraakRepository,
                              AfspraakPlanningService afspraakPlanningService,
                              GetuigenRepository getuigenRepository,
                              TrouwboekjeRepository trouwboekjeRepository,
                              IntakeKeuzeRepository intakeKeuzeRepository,
                              PersonLookupService personLookupService,
                              Clock clock,
                              ApplicationEventPublisher eventPublisher,
                              EntityManager entityManager,
                              CurrentUserProvider currentUserProvider,
                              DossiernummerService dossiernummerService) {
        this.dossierRepository = dossierRepository;
        this.locatieRepository = locatieRepository;
        this.marriageTypeRepository = marriageTypeRepository;
        this.afspraakRepository = afspraakRepository;
        this.afspraakPlanningService = afspraakPlanningService;
        this.getuigenRepository = getuigenRepository;
        this.trouwboekjeRepository = trouwboekjeRepository;
        this.intakeKeuzeRepository = intakeKeuzeRepository;
        this.personLookupService = personLookupService;
        this.clock = clock;
        this.eventPublisher = eventPublisher;
        this.entityManager = entityManager;
        this.currentUserProvider = currentUserProvider;
        this.dossiernummerService = dossiernummerService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntakeMarriageTypeDto> findAllMarriageTypes() {
        return intakeKeuzeRepository.findHuwelijkstypen().stream()
                .sorted(Comparator.comparing(HuwelijkstypeKeuze::soort))
                .map(type -> new IntakeMarriageTypeDto(
                        type.id(),
                        type.soort(),
                        type.titel(),
                        type.prijs(),
                        "Vanaf",
                        Arrays.stream(type.tekst().split("\n"))
                                .map(String::trim)
                                .filter(s -> !s.isEmpty())
                                .toList(),
                        afspraakPlanningService.findEersteGelegenheid(type.id()),
                        type.active(),
                        type.locatieId(),
                        type.locatieNaam()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartnerGegevensDto> findPartnerGegevens(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        List<PartnerGegevensDto> result = new ArrayList<>();
        for (HuwelijksDossiersPartnerEntity partner : dossier.getPartners()) {
            result.add(convertToDto(partner));
        }
        return result;
    }

    /**
     * De naam uit de BRP voor de dossierslijst. Een onbereikbare BRP laat het koppelen van de partner niet mislukken:
     * de dossierslijst zoekt de naam dan zelf op.
     */
    private String brpNaam(BurgerServiceNummer bsn) {
        try {
            return personLookupService.findByBsn(bsn).map(PersonInfo::naam).orElse(null);
        } catch (RuntimeException e) {
            LOG.warn("Naam van partner niet uit de BRP gehaald; de dossierslijst zoekt hem later op", e);
            return null;
        }
    }

    private PartnerGegevensDto convertToDto(HuwelijksDossiersPartnerEntity partner) {
        BurgerServiceNummer bsn = partner.getBsn();
        if (bsn == null) {
            // Partner zonder BSN: de persoonsgegevens zijn door een medewerker ingevoerd
            return new PartnerGegevensDto(partner.getVolgorde(), null, partner.getBuitenlandsPersoonsnummer(),
                    partner.getAchternaam(), partner.getVoornamen(), partner.getGeboortedatum(),
                    partner.getGeboorteplaats(), partner.getNationaliteit(), partner.getBurgerlijkeStaat(),
                    partner.getTelefoonnummer(), partner.getEmailadres(), partner.getGekozenAchternaam(), partner.getVersie());
        }
        Optional<PersonInfo> personInfo = personLookupService.findByBsn(bsn);
        if (personInfo.isEmpty()) {
            return new PartnerGegevensDto(partner.getVolgorde(), bsn, null, "Onbekend", bsn.getValue(), null, "",
                    "Onbekend", "Onbekend",
                    partner.getTelefoonnummer(), partner.getEmailadres(), partner.getGekozenAchternaam(), partner.getVersie());
        }
        PersonInfo info = personInfo.get();
        return new PartnerGegevensDto(partner.getVolgorde(), bsn, null, info.achternaam(), info.voornamen(),
                info.geboortedatum(), info.geboorteplaats(), info.nationaliteit(), info.burgerlijkeStaat(),
                partner.getTelefoonnummer(), partner.getEmailadres(), partner.getGekozenAchternaam(), partner.getVersie());
    }

    @Override
    @Transactional
    public UUID create(CreateDossierDto dto) {
        // De lock op het huwelijkstype laat gelijktijdige keuzes (snel meerdere keren klikken) op elkaar wachten.
        // Daarna ziet deze transactie het dossier dat een eerdere klik heeft gecommit, en wijzigt het dat.
        MarriageTypeEntity huwelijkstype = huwelijkstype(dto.huwelijkstypeId());
        TrouwlocatieEntity locatie = dto.locatieId() != null
                ? locatieRepository.findById(dto.locatieId()).orElse(null)
                : null;
        Optional<HuwelijksDossierEntity> bestaand = dto.bsn1() != null ? findActiefDossier(dto.bsn1()) : Optional.empty();
        if (bestaand.isPresent()) {
            HuwelijksDossierEntity dossier = getWijzigbaarDossier(bestaand.get().getUuid());
            wijzigCeremonie(dossier, dto.registratieType(), huwelijkstype, locatie);
            return dossier.getUuid();
        }

        HuwelijksDossierEntity entity = new HuwelijksDossierEntity(
                dossiernummerService.volgendDossiernummer(LocalDate.now(clock)), AanmaakKanaal.ONLINE, null);
        entity.legWorkflowVast(DossierStatus.CONCEPT, null, "burger", LocalDateTime.now(clock));
        entity.wijzigCeremonie(dto.registratieType(), huwelijkstype, locatie);
        if (dto.bsn1() != null) {
            entity.voegPartnerToe(dto.bsn1(), brpNaam(dto.bsn1()));
        }
        return dossierRepository.save(entity).getUuid();
    }

    @Override
    @Transactional
    public void updateIntake(UUID dossierId, ChangeIntakeDto dto) {
        HuwelijksDossierEntity e = getWijzigbaarDossier(dossierId);
        wijzigCeremonie(e, dto.registratieType(), huwelijkstype(dto.huwelijkstypeId()), dto.locatieId() != null
                ? locatieRepository.findById(dto.locatieId()).orElse(null)
                : null);
    }

    /**
     * Kiest de burger een andere ceremonie, dan passen de datum, de getuigen, het aantal bezoekers en de extra's
     * mogelijk niet meer: het aantal getuigen, de locatie en het tarief horen bij de ceremonie. Die vervallen dan,
     * zodat de burger ze opnieuw invult. Kiest de burger dezelfde ceremonie opnieuw, dan blijft alles staan.
     */
    private void wijzigCeremonie(HuwelijksDossierEntity dossier, RegistratieType registratieType,
                                 MarriageTypeEntity huwelijkstype, TrouwlocatieEntity locatie) {
        boolean andereCeremonie = !Objects.equals(dossier.getHuwelijkstype().getId(), huwelijkstype.getId());
        dossier.wijzigCeremonie(registratieType, huwelijkstype, locatie);
        if (andereCeremonie) {
            dossier.wisExtrasEnAantalBezoekers();
            getuigenRepository.deleteByDossier_Id(dossier.getId());
            afspraakRepository.deleteByDossier_Id(dossier.getId());
        }
    }

    private MarriageTypeEntity huwelijkstype(long id) {
        return marriageTypeRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Huwelijkstype niet gevonden: " + id));
    }

    @Override
    @Transactional
    public void slaTaalOp(UUID dossierId, CeremonieTaal taal) {
        getWijzigbaarDossier(dossierId).wijzigTaal(taal);
    }

    @Override
    @Transactional
    public void slaAantalBezoekersOp(UUID dossierId, int aantalBezoekers) {
        getWijzigbaarDossier(dossierId).wijzigAantalBezoekers(aantalBezoekers);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BeschikbareLocatieDto> findBeschikbareLocaties(UUID dossierId) {
        var locatiePlanning = afspraakPlanningService.findBeschikbareLocaties(dossierId);
        return locatieRepository.findAllProjectedUnpaged().stream()
                .filter(locatie -> locatiePlanning.locatieIds().contains(locatie.id()))
                .sorted(Comparator.comparing(ListLocatieDto::vrijeLocatie).reversed()
                        .thenComparing(ListLocatieDto::naam))
                .map(locatie -> new BeschikbareLocatieDto(locatie.id(), locatie.naam(), locatie.fotoUrl(),
                        locatie.omschrijving(), locatie.detailUrl(), locatie.vrijeLocatie(),
                        locatiePlanning.prijzen().get(locatie.id())))
                .toList();
    }

    @Override
    @Transactional
    public void kiesLocatie(UUID dossierId, long locatieId) {
        HuwelijksDossierEntity dossier = getWijzigbaarDossier(dossierId);
        if (dossier.getCeremonieSoort() != CeremonieSoort.GROOT) {
            throw new IllegalStateException("Een trouwlocatie kiezen kan alleen bij een grote ceremonie");
        }
        TrouwlocatieEntity locatie = locatieRepository.findById(locatieId)
                .orElseThrow(() -> new IllegalArgumentException("Trouwlocatie niet gevonden: " + locatieId));
        if (!afspraakPlanningService.findBeschikbareLocaties(dossierId).locatieIds().contains(locatieId)) {
            throw new IllegalStateException("De gekozen locatie is niet beschikbaar voor deze ceremonie");
        }
        dossier.wijzigCeremonie(dossier.getRegistratieType(), dossier.getHuwelijkstype(), locatie);
        afspraakPlanningService.verplaatsAfspraakNaarGekozenLocatie(dossierId);
    }

    @Override
    @Transactional
    public void slaVrijeTrouwlocatieOp(UUID dossierId, SaveVrijeTrouwlocatieDto dto) {
        TrouwlocatieEntity locatie = locatieRepository.findFirstByVrijeLocatieTrue()
                .orElseThrow(() -> new IllegalStateException("Geen vrije trouwlocatie beheerd"));
        getWijzigbaarDossier(dossierId).kiesVrijeTrouwlocatie(locatie, dto);
        afspraakPlanningService.verplaatsAfspraakNaarGekozenLocatie(dossierId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VrijeTrouwlocatieDto> findVrijeTrouwlocatie(UUID dossierId) {
        return Optional.ofNullable(getDossier(dossierId).getVrijeTrouwlocatie())
                .map(locatie -> new VrijeTrouwlocatieDto(locatie.getNaam(), locatie.getAdres(),
                        locatie.getTelefoonnummer(), locatie.getContactpersoon(), locatie.isGoedgekeurd()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findDossierIdByBsn(BurgerServiceNummer bsn) {
        return findActiefDossier(bsn).map(HuwelijksDossierEntity::getUuid);
    }

    @Override
    @Transactional(readOnly = true)
    public DossierAccessOutcome resolveAccess(UUID requestedDossierId, BurgerServiceNummer bsn) {
        Optional<HuwelijksDossierEntity> eigenDossier = findActiefDossier(bsn);
        if (eigenDossier.isPresent() && eigenDossier.get().getUuid().equals(requestedDossierId)) {
            return new DossierAccessOutcome(DossierAccessOutcome.Scenario.GRANTED, requestedDossierId);
        }

        boolean uitgenodigd = dossierRepository.findByUuid(requestedDossierId)
                .filter(requested -> requested.getStatus() == DossierStatus.CONCEPT)
                .map(requested -> requested.getPartners().size() < 2)
                .orElse(false);

        if (eigenDossier.isEmpty()) {
            return uitgenodigd
                    ? new DossierAccessOutcome(DossierAccessOutcome.Scenario.INVITED, requestedDossierId)
                    : new DossierAccessOutcome(DossierAccessOutcome.Scenario.NOT_AUTHORIZED, null);
        }
        UUID eigenDossierId = eigenDossier.get().getUuid();
        if (!uitgenodigd) {
            return new DossierAccessOutcome(DossierAccessOutcome.Scenario.SWITCHED_DOSSIER, eigenDossierId);
        }
        return vervaltBijAccepteren(eigenDossier.get())
                ? new DossierAccessOutcome(DossierAccessOutcome.Scenario.INVITED, requestedDossierId)
                : new DossierAccessOutcome(DossierAccessOutcome.Scenario.INVITATION_BLOCKED, eigenDossierId);
    }

    /**
     * Alleen een concept waarin de burger nog alleen staat en de workflow annulering toestaat,
     * mag vervallen wanneer hij een uitnodiging accepteert.
     */
    private static boolean vervaltBijAccepteren(HuwelijksDossierEntity eigenDossier) {
        return eigenDossier.getStatus() == DossierStatus.CONCEPT && eigenDossier.getPartners().size() == 1;
    }

    private Optional<HuwelijksDossierEntity> findActiefDossier(BurgerServiceNummer bsn) {
        return dossierRepository.findByPartners_BsnAndStatusIn(bsn, DossierStatus.ACTIEVE_STATUSSEN);
    }

    @Override
    @Transactional
    public void acceptInvitation(UUID dossierId, BurgerServiceNummer bsn) {
        // Vergrendel het dossier en het eventuele eigen concept vóór de controles, in een vaste volgorde: zo kunnen twee
        // burgers die elkaars uitnodiging accepteren niet op elkaar blijven wachten.
        Optional<UUID> eigenDossierId = findDossierIdByBsn(bsn);
        Stream.concat(Stream.of(dossierId), eigenDossierId.stream()).distinct().sorted().forEach(this::lockDossier);

        DossierAccessOutcome.Scenario scenario = resolveAccess(dossierId, bsn).scenario();
        if (scenario == DossierAccessOutcome.Scenario.GRANTED) {
            // Al partner van dit dossier: een tweede klik op accepteren.
            return;
        }
        if (scenario != DossierAccessOutcome.Scenario.INVITED) {
            throw new IllegalStateException("Toegang geweigerd: BSN is niet uitgenodigd voor dit dossier");
        }
        Optional<HuwelijksDossierEntity> eigenConcept = findActiefDossier(bsn);
        if (!eigenConcept.map(HuwelijksDossierEntity::getUuid).equals(eigenDossierId)) {
            throw new IllegalStateException("Het eigen dossier is intussen gewijzigd");
        }
        eigenConcept.ifPresent(concept -> concept.annuleerWorkflow("burger", LocalDateTime.now(clock)));
        getDossier(dossierId).voegPartnerToe(bsn, brpNaam(bsn));
    }

    @Override
    @Transactional(readOnly = true)
    public DossierSamenvattingDto findByDossierId(UUID id) {
        HuwelijksDossierEntity e = getDossier(id);

        LocalDateTime datumTijdHuwelijk = findDatumTijdHuwelijk(e);

        String locatieNaam = e.getVrijeTrouwlocatie() != null ? e.getVrijeTrouwlocatie().getNaam()
                : e.getLocatie() != null ? e.getLocatie().getNaam() : null;

        Bedrag prijs = e.getHuwelijkstype().getPrijs();
        Bedrag locatiePrijs = afspraakRepository.findFirstByDossier_Id(e.getId())
                .map(AfspraakEntity::getLocatiePrijs)
                .orElse(null);

        long aantalGetuigenIngevuld = getuigenRepository.countByDossier_IdAndNaamIsNotNull(e.getId());
        boolean getuigenBevestigd = aantalGetuigenIngevuld >= vereistAantalGetuigen(e);
        boolean getuigenGedeeltelijkIngevuld = aantalGetuigenIngevuld > 0 && !getuigenBevestigd;

        int aantalGekozenAchternamen = aantalGekozenAchternamen(e);

        List<SidebarExtraItemDto> extraItems = new ArrayList<>();
        if (e.isRingenUitwisselen()) {
            extraItems.add(new SidebarExtraItemDto("Ringen uitwisselen", null));
        }
        if (e.isMuziek()) {
            extraItems.add(new SidebarExtraItemDto("Muziek", null));
        }
        if (e.getTrouwboekje() != null) {
            String trouwboekjeNaam = e.getTrouwboekje().getNaam();
            extraItems.add(new SidebarExtraItemDto(
                    formatTrouwboekjeNaam(trouwboekjeNaam),
                    e.getTrouwboekje().getPrijs()));
        }
        if (e.isInternationaleAkte()) {
            extraItems.add(new SidebarExtraItemDto("Internationale huwelijksakte", internationaleAktePrijs(e)));
        }

        Bedrag totalPrijs = extraItems.stream()
                .map(SidebarExtraItemDto::prijs)
                .filter(Objects::nonNull)
                .reduce(locatiePrijs != null ? locatiePrijs : Bedrag.ZERO, Bedrag::plus);

        List<SidebarExtraItemDto> maatwerk = e.getBetaalmutaties().stream()
                .filter(BetaalmutatieEntity::isBijAanvraag)
                .map(mutatie -> new SidebarExtraItemDto(mutatie.getOmschrijving(), mutatie.getBedrag()))
                .toList();

        return new DossierSamenvattingDto(
                e.getUuid(),
                e.getRegistratieType(),
                e.getTaal(),
                e.getAantalBezoekers(),
                e.getCeremonieSoort(),
                e.getHuwelijkstype().getTitel(),
                prijs,
                datumTijdHuwelijk,
                locatieNaam,
                locatiePrijs,
                false,
                getuigenBevestigd,
                getuigenGedeeltelijkIngevuld,
                extraItems,
                maatwerk,
                e.isExtrasDoorlopen(),
                aantalGekozenAchternamen,
                e.getPartners().size() == 2,
                totalPrijs,
                e.getStatus(),
                e.getIngediendOp(),
                ontbrekendeOnderdelen(e));
    }

    @Override
    @Transactional(readOnly = true)
    public DossierStatus findStatus(UUID dossierId) {
        return getDossier(dossierId).getStatus();
    }

    @Override
    @Transactional
    public void dienIn(UUID dossierId) {
        dienIn(dossierId, true);
    }

    @Override
    @Transactional
    public void dienInZonderBevestigingsmail(UUID dossierId) {
        dienIn(dossierId, false);
    }

    private void dienIn(UUID dossierId, boolean bevestigingsmail) {
        HuwelijksDossierEntity dossier = lockDossier(dossierId);
        controleerIndienbaar(dossier, dossierId);
        legIndieningVast(dossier, bevestigingsmail);
    }

    @Override
    @Transactional
    public boolean dienInNaBetaling(UUID dossierId) {
        HuwelijksDossierEntity dossier = lockDossier(dossierId);
        if (dossier.getStatus() != DossierStatus.CONCEPT) {
            return false;
        }
        legIndieningVast(dossier, true);
        return true;
    }

    private HuwelijksDossierEntity lockDossier(UUID dossierId) {
        entityManager.flush();
        HuwelijksDossierEntity dossier = dossierRepository.findByUuid(dossierId)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + dossierId));
        entityManager.lock(dossier, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(dossier);
        return dossier;
    }

    private void controleerIndienbaar(HuwelijksDossierEntity dossier, UUID dossierId) {
        if (dossier.getStatus() != DossierStatus.CONCEPT) {
            throw new DossierNietWijzigbaarException(dossierId, dossier.getStatus(), DossierStatus.CONCEPT);
        }
        if (!ontbrekendeOnderdelen(dossier).isEmpty()) {
            throw new DossierNietCompleetException(dossierId);
        }
    }

    private void legIndieningVast(HuwelijksDossierEntity dossier, boolean bevestigingsmail) {
        UUID dossierId = dossier.getUuid();
        LocalDateTime ingediendOp = LocalDateTime.now(clock);
        String actor = actorVoorIndiening(currentUserProvider.getCurrentUser());
        dossier.legWorkflowVast(DossierStatus.INGEDIEND, dossier.getBehandelaar(), actor, ingediendOp);
        dossier.setIngediendOp(ingediendOp);
        dossier.setInternationaleAktePrijs(dossier.isInternationaleAkte()
                ? InternationaleAkteTarief.prijsOp(ingediendOp.toLocalDate())
                : null);
        eventPublisher.publishEvent(new DossierIngediendEvent(dossierId, bevestigingsmail));
    }

    private static String actorVoorIndiening(AuthenticatedUser user) {
        if (isBekendeMedewerker(user)) {
            return user.getUserId();
        }
        return user != null && user.hasRole("BURGER") ? "burger" : "systeem";
    }

    private static boolean isBekendeMedewerker(AuthenticatedUser user) {
        if (user == null || user.getUserId() == null || user.getUserId().isBlank()
                || user.getUserId().length() > 255
                || AuthenticatedUser.UNKNOWN_USER_ID.equals(user.getUserId())) {
            return false;
        }
        return user.getRoles().stream().anyMatch(Roles.ALLE::contains);
    }

    @Override
    @Transactional(readOnly = true)
    public Bedrag findInternationaleAktePrijs(UUID dossierId) {
        return internationaleAktePrijs(getDossier(dossierId));
    }

    /**
     * De bij het indienen vastgelegde prijs; zolang het dossier nog niet is ingediend het tarief van vandaag.
     */
    private Bedrag internationaleAktePrijs(HuwelijksDossierEntity dossier) {
        return dossier.getInternationaleAktePrijs() != null
                ? dossier.getInternationaleAktePrijs()
                : InternationaleAkteTarief.prijsOp(LocalDate.now(clock));
    }

    /**
     * Een dossier is compleet wanneer de taal, datum en locatie gekozen zijn, beide partners hun achternaam
     * hebben gekozen, hun identiteit vaststaat en alle vereiste getuigen en het aantal bezoekers zijn ingevuld.
     */
    private List<OntbrekendOnderdeel> ontbrekendeOnderdelen(HuwelijksDossierEntity dossier) {
        List<OntbrekendOnderdeel> ontbrekend = new ArrayList<>();
        if (dossier.getTaal() == null) {
            ontbrekend.add(OntbrekendOnderdeel.TAAL);
        }
        if (findDatumTijdHuwelijk(dossier) == null) {
            ontbrekend.add(OntbrekendOnderdeel.DATUM);
        }
        if (dossier.getLocatie() == null && dossier.getVrijeTrouwlocatie() == null) {
            ontbrekend.add(OntbrekendOnderdeel.LOCATIE);
        }
        if (dossier.getPartners().size() != 2) {
            ontbrekend.add(OntbrekendOnderdeel.PARTNER_GEKOPPELD);
        }
        if (aantalGekozenAchternamen(dossier) != 2) {
            ontbrekend.add(OntbrekendOnderdeel.ACHTERNAMEN);
        }
        if (dossier.getPartners().stream().anyMatch(HuwelijksDossiersPartnerEntity::isIdentiteitNogControleren)) {
            ontbrekend.add(OntbrekendOnderdeel.IDENTITEIT);
        }
        if (getuigenRepository.countByDossier_IdAndNaamIsNotNull(dossier.getId()) < vereistAantalGetuigen(dossier)) {
            ontbrekend.add(OntbrekendOnderdeel.GETUIGEN);
        }
        if (dossier.getAantalBezoekers() == null) {
            ontbrekend.add(OntbrekendOnderdeel.AANTAL_BEZOEKERS);
        }
        return List.copyOf(ontbrekend);
    }

    private LocalDateTime findDatumTijdHuwelijk(HuwelijksDossierEntity dossier) {
        return afspraakRepository.findFirstByDossier_Id(dossier.getId())
                .map(a -> LocalDateTime.of(a.getDatum(), a.getStartTijd()))
                .orElse(null);
    }

    private static int vereistAantalGetuigen(HuwelijksDossierEntity dossier) {
        return dossier.getCeremonieSoort().getMinAantalGetuigen();
    }

    private static int aantalGekozenAchternamen(HuwelijksDossierEntity dossier) {
        return (int) dossier.getPartners().stream()
                .filter(p -> p.getGekozenAchternaam() != null)
                .count();
    }

    private static String formatTrouwboekjeNaam(String naam) {
        if (naam == null || naam.isBlank()) {
            return "Trouwboekje";
        }
        String schoonNaam = naam.trim();
        if (schoonNaam.toLowerCase(Locale.ROOT).contains("trouwboekje")) {
            return schoonNaam;
        }
        return "Trouwboekje " + schoonNaam.toLowerCase(Locale.ROOT);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<LocalDate> findBeschikbareDatums(UUID dossierId, YearMonth maand) {
        return afspraakPlanningService.findBeschikbareDatums(dossierId, maand);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocalDateTime> findBeschikbareSlots(UUID dossierId, YearMonth maand) {
        return afspraakPlanningService.findBeschikbareSlots(dossierId, maand);
    }

    @Override
    @Transactional(readOnly = true)
    public Collection<LocalDateTime> findAllBeschikbareSlots(UUID dossierId) {
        return afspraakPlanningService.findAllBeschikbareSlots(dossierId);
    }

    @Override
    @Transactional(readOnly = true)
    public LocalDateTime findDatumTijdHuwelijk(UUID dossierId) {
        return findDatumTijdHuwelijk(getDossier(dossierId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocalTime> findBeschikbareTijden(UUID dossierId, LocalDate datum) {
        return afspraakPlanningService.findBeschikbareTijden(dossierId, datum);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTijdslotVervallen(UUID dossierId) {
        return afspraakPlanningService.isTijdslotVervallen(dossierId);
    }

    @Override
    @Transactional
    public void slaAfspraakOp(UUID dossierId, LocalDate datum, LocalTime startTijd) {
        getWijzigbaarDossier(dossierId);
        afspraakPlanningService.boekAfspraak(dossierId, datum, startTijd);
    }

    @Override
    @Transactional
    public void verwijderAfspraak(UUID dossierId) {
        getWijzigbaarDossier(dossierId);
        afspraakPlanningService.verwijderAfspraak(dossierId);
    }

    private HuwelijksDossierEntity getDossier(UUID uuid) {
        return dossierRepository.findByUuid(uuid)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + uuid));
    }

    /**
     * Haalt een dossier op dat de burger nog mag wijzigen, d.w.z. met status {@link DossierStatus#CONCEPT} en zonder
     * lopende betaling: wat betaald wordt, moet ook worden ingediend.
     */
    private HuwelijksDossierEntity getWijzigbaarDossier(UUID uuid) {
        HuwelijksDossierEntity dossier = getDossier(uuid);
        if (dossier.getStatus() != DossierStatus.CONCEPT) {
            throw new DossierNietWijzigbaarException(uuid, dossier.getStatus(), DossierStatus.CONCEPT);
        }
        if (dossier.heeftLopendeRegistratieBetaling()) {
            throw new BetalingLooptAlException("Dossier " + uuid + " wijzigt niet terwijl er een betaling loopt");
        }
        return dossier;
    }

    @Override
    @Transactional(readOnly = true)
    public List<GetuigeDto> findGetuigen(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        return getuigenRepository.findGetuigen(dossier.getId());
    }

    @Override
    @Transactional
    public void slaGetuigenOp(UUID dossierId, List<SaveGetuigenDto> getuigen) {
        HuwelijksDossierEntity dossier = getWijzigbaarDossier(dossierId);
        getuigenRepository.deleteByDossier_Id(dossier.getId());
        for (SaveGetuigenDto dto : getuigen) {
            if (dto.naam() == null || dto.naam().isBlank()) {
                continue;
            }
            GetuigeEntity entity = new GetuigeEntity(dossier, dto.volgnummer());
            entity.setNaam(dto.naam());
            getuigenRepository.save(entity);
        }
    }

    @Override
    @Transactional
    public void slaGetuigeOp(UUID dossierId, SaveGetuigenDto dto) {
        HuwelijksDossierEntity dossier = getWijzigbaarDossier(dossierId);
        GetuigeEntity entity = getuigenRepository
                .findByDossier_IdAndVolgnummer(dossier.getId(), dto.volgnummer())
                .orElseGet(() -> new GetuigeEntity(dossier, dto.volgnummer()));
        entity.setNaam(dto.naam());
        getuigenRepository.save(entity);
    }

    @Override
    @Transactional
    public void slaPartnerGegevensOp(UUID dossierId, int volgorde, String gekozenAchternaam) {
        HuwelijksDossiersPartnerEntity partner = getPartner(getWijzigbaarDossier(dossierId), volgorde);
        partner.setGekozenAchternaam(gekozenAchternaam);
    }

    @Override
    @Transactional
    public long slaContactGegevensOp(UUID dossierId, int volgorde, long versie,
                                     Telefoonnummer telefoonnummer, Emailadres emailadres) {
        HuwelijksDossiersPartnerEntity partner = getPartner(getWijzigbaarDossier(dossierId), volgorde);
        if (partner.getVersie() != versie) {
            throw new OptimisticLockingFailureException("Contactgegevens van partner in dossier " + dossierId
                    + " zijn gewijzigd: versie " + partner.getVersie() + ", verwacht " + versie);
        }
        partner.setTelefoonnummer(telefoonnummer);
        partner.setEmailadres(emailadres);
        // Flush, zodat Hibernate de versie ophoogt (en controleert) voordat we hem teruggeven
        dossierRepository.flush();
        return partner.getVersie();
    }

    private static HuwelijksDossiersPartnerEntity getPartner(HuwelijksDossierEntity dossier, int volgorde) {
        return dossier.getPartners().stream()
                .filter(p -> p.getVolgorde() == volgorde)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Dossier " + dossier.getUuid() + " heeft geen partner " + volgorde));
    }

    @Override
    @Transactional
    public void delete(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        afspraakRepository.deleteByDossier_Id(dossier.getId());
        getuigenRepository.deleteByDossier_Id(dossier.getId());
        dossierRepository.delete(dossier);
    }

    @Override
    @Transactional(readOnly = true)
    public SaveExtrasDto findExtrasSelecties(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        Long trouwboekjeId = dossier.getTrouwboekje() != null ? dossier.getTrouwboekje().getId() : null;
        return new SaveExtrasDto(dossier.isRingenUitwisselen(), dossier.isMuziek(), trouwboekjeId, dossier.isInternationaleAkte());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrouwboekjeKeuzeDto> findActieveTrouwboekjes() {
        return intakeKeuzeRepository.findActieveTrouwboekjes(LocalDate.now(clock));
    }

    @Override
    @Transactional
    public void slaExtrasOp(UUID dossierId, SaveExtrasDto dto) {
        HuwelijksDossierEntity dossier = getWijzigbaarDossier(dossierId);
        dossier.wijzigExtras(dto.ringenUitwisselen(), dto.muziek(), dto.trouwboekjeId() != null
                ? trouwboekjeRepository.findById(dto.trouwboekjeId()).orElse(null)
                : null, dto.internationaleAkte());
    }

    @Override
    @Transactional
    public void markeerExtrasDoorlopen(UUID dossierId) {
        getWijzigbaarDossier(dossierId).markeerExtrasDoorlopen();
    }
}
