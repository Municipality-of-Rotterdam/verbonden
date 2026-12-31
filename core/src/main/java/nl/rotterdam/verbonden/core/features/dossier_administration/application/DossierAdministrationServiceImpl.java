package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.betaling_administration.application.BetalingAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierOverzichtDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.AfspraakInVerledenException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BetaalmutatieNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import nl.rotterdam.verbonden.core.persistence.BetaalmutatieEntity;
import nl.rotterdam.verbonden.core.persistence.BetalingEntity;
import nl.rotterdam.verbonden.core.domain.BuitenlandsPersoonsnummer;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BaliebetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BestandNietToegestaanException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BehandelaarFilter;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBaliebetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBijlageType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.IndienenZonderBetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeExtrasDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangePartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreatePartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerToevoegenNietMogelijkException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingLooptAlException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBalieDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailPartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.InzageActie;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierZoekResultaat;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerHeeftAlDossierException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerNietInBrpException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PersoonsgegevensDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierAdministrationRepository;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierBestandRepository;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierInzageRepository;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierNotitieRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.AfspraakPlanningService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.DossiernummerService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietWijzigbaarException;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetaalSaldo;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SidebarExtraItemDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.InternationaleAkteTarief;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TrouwboekjeKeuzeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.GetuigenRepository;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.repository.MarriageTypeRepository;
import nl.rotterdam.verbonden.core.features.location_administration.repository.LocatieRepository;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.repository.TrouwboekjeRepository;
import nl.rotterdam.verbonden.core.identity.AuthenticatedUser;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.identity.PersonInfo;
import nl.rotterdam.verbonden.core.identity.PersonLookupService;
import nl.rotterdam.verbonden.core.persistence.DossierBestandEntity;
import nl.rotterdam.verbonden.core.persistence.DossierInzageEntity;
import nl.rotterdam.verbonden.core.persistence.DossierMailEntity;
import nl.rotterdam.verbonden.core.persistence.DossierNotitieEntity;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailVerzendingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailPogingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_mail.repository.DossierMailRepository;
import nl.rotterdam.verbonden.core.persistence.GetuigeEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossiersPartnerEntity;
import nl.rotterdam.verbonden.core.persistence.MarriageTypeEntity;
import nl.rotterdam.verbonden.core.persistence.TrouwlocatieEntity;
import jakarta.persistence.EntityManager;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class DossierAdministrationServiceImpl implements DossierAdministrationService {

    private static final int MAX_LENGTE_BESTANDSNAAM = 255;

    private final DossierAdministrationRepository dossierAdministrationRepository;
    private final DossierBestandRepository dossierBestandRepository;
    private final DossierInzageRepository dossierInzageRepository;
    private final DossierMailRepository dossierMailRepository;
    private final DossierNotitieRepository dossierNotitieRepository;
    private final GetuigenRepository getuigenRepository;
    private final MarriageTypeRepository marriageTypeRepository;
    private final LocatieRepository locatieRepository;
    private final TrouwboekjeRepository trouwboekjeRepository;
    private final MarriageIntakeService marriageIntakeService;
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final AfspraakPlanningService afspraakPlanningService;
    private final PersonLookupService personLookupService;
    private final DossierLijstMapper lijstMapper;
    private final CurrentUserProvider currentUserProvider;
    private final BetalingAdministrationService betalingAdministrationService;
    private final Clock clock;
    private final DossierWorkflowService workflowService;
    private final DossiernummerService dossiernummerService;
    private final EntityManager entityManager;

    DossierAdministrationServiceImpl(DossierAdministrationRepository dossierAdministrationRepository,
                                     DossierBestandRepository dossierBestandRepository,
                                     DossierInzageRepository dossierInzageRepository,
                                     DossierMailRepository dossierMailRepository,
                                     DossierNotitieRepository dossierNotitieRepository,
                                     GetuigenRepository getuigenRepository,
                                     MarriageTypeRepository marriageTypeRepository,
                                     LocatieRepository locatieRepository,
                                     TrouwboekjeRepository trouwboekjeRepository,
                                     MarriageIntakeService marriageIntakeService,
                                     AfspraakPlanningService afspraakPlanningService,
                                     PersonLookupService personLookupService,
                                     CurrentUserProvider currentUserProvider,
                                     BetalingAdministrationService betalingAdministrationService,
                                     Clock clock,
                                     DossierWorkflowService workflowService,
                                     DossierLijstMapper lijstMapper,
                                     DossiernummerService dossiernummerService,
                                     EntityManager entityManager) {
        this.dossierAdministrationRepository = dossierAdministrationRepository;
        this.dossierBestandRepository = dossierBestandRepository;
        this.dossierInzageRepository = dossierInzageRepository;
        this.dossierMailRepository = dossierMailRepository;
        this.dossierNotitieRepository = dossierNotitieRepository;
        this.getuigenRepository = getuigenRepository;
        this.marriageTypeRepository = marriageTypeRepository;
        this.locatieRepository = locatieRepository;
        this.trouwboekjeRepository = trouwboekjeRepository;
        this.marriageIntakeService = marriageIntakeService;
        this.afspraakPlanningService = afspraakPlanningService;
        this.personLookupService = personLookupService;
        this.lijstMapper = lijstMapper;
        this.currentUserProvider = currentUserProvider;
        this.betalingAdministrationService = betalingAdministrationService;
        this.clock = clock;
        this.workflowService = workflowService;
        this.dossiernummerService = dossiernummerService;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListDossierDto> search(String zoekterm, AanmaakKanaal kanaal, Pageable pageable) {
        return dossierAdministrationRepository.search(zoekterm == null ? "" : zoekterm, kanaal,
                        BehandelaarFilter.ALLE_DOSSIERS.name(), null, pageable).stream()
                .map(lijstMapper::naarListDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DossierOverzichtDto> findOverzicht() {
        return dossierAdministrationRepository.findOverzicht();
    }

    @Override
    @Transactional(readOnly = true)
    public long count(String zoekterm, AanmaakKanaal kanaal) {
        return dossierAdministrationRepository.countByZoekterm(zoekterm == null ? "" : zoekterm, kanaal,
                BehandelaarFilter.ALLE_DOSSIERS.name(), null);
    }

    @Override
    @Transactional
    public DossierDetailDto findDetail(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        DossierSamenvattingDto samenvatting = marriageIntakeService.findByDossierId(dossierId);

        List<DetailPartnerDto> partners = marriageIntakeService.findPartnerGegevens(dossierId).stream()
                .map(gegevens -> {
                    HuwelijksDossiersPartnerEntity partner = getPartner(dossier, gegevens.volgorde());
                    return new DetailPartnerDto(gegevens,
                            partner.getIdentiteitGecontroleerdDoor(), partner.getIdentiteitGecontroleerdOp(),
                            partner.isIdentiteitNogControleren());
                })
                .toList();

        ChangeExtrasDto extraKeuzes = new ChangeExtrasDto(
                dossier.isRingenUitwisselen(),
                dossier.isMuziek(),
                dossier.getTrouwboekje() != null ? dossier.getTrouwboekje().getId() : null,
                dossier.isInternationaleAkte());

        registreerInzage(dossierId, InzageActie.DOSSIER_BEKEKEN);

        BetaalSaldo saldo = dossier.saldo(samenvatting);
        List<ListBetaalmutatieDto> betaalmutaties = betaalmutaties(dossier, saldo);
        return new DossierDetailDto(
                dossierId,
                dossier.getDossiernummer(),
                dossier.getStatus(),
                dossier.getKanaal(),
                dossier.getAangemaaktDoor(),
                dossier.getAangemaaktOp(),
                dossier.getIngediendOp(),
                dossier.getRegistratieType(),
                dossier.getHuwelijkstype().getId(),
                dossier.getCeremonieSoort(),
                dossier.getTaal(),
                dossier.getAantalBezoekers(),
                dossier.getLocatie() == null ? null : dossier.getLocatie().getId(),
                samenvatting.huwelijksLocatie(),
                marriageIntakeService.findVrijeTrouwlocatie(dossierId).orElse(null),
                samenvatting.datumTijdHuwelijk(),
                samenvatting.locatiePrijs(),
                partners,
                getuigen(dossier),
                samenvatting.extras(),
                extraKeuzes,
                samenvatting.totalPrijs(),
                samenvatting.ontbrekendeOnderdelen(),
                dossierBestandRepository.findOverzichtByDossierId(dossier.getId()),
                betalingAdministrationService.findByDossierId(dossierId),
                betaalmutaties,
                handmatig(betaalmutaties),
                teVeelBetaald(dossier, saldo).orElse(null));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Bedrag> findTeVeelBetaald(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        return teVeelBetaald(dossier, saldo(dossier));
    }

    /**
     * Hoeveel het paar te veel heeft betaald, na verrekening met de open betaalmutaties; zie {@link BetaalSaldo}.
     * Leeg zonder afspraak: dan staat de prijs nog niet vast.
     */
    private static Optional<Bedrag> teVeelBetaald(HuwelijksDossierEntity dossier, BetaalSaldo saldo) {
        return dossier.getStatus().isBetaalmutatieMogelijk() ? saldo.teVeelBetaald() : Optional.empty();
    }

    private BetaalSaldo saldo(HuwelijksDossierEntity dossier) {
        return dossier.saldo(marriageIntakeService.findByDossierId(dossier.getUuid()));
    }

    private static List<ListBetaalmutatieDto> betaalmutaties(HuwelijksDossierEntity dossier, BetaalSaldo saldo) {
        return dossier.getBetaalmutaties().stream()
                .map(mutatie -> new ListBetaalmutatieDto(
                            mutatie.getId(),
                            mutatie.getOmschrijving(),
                            mutatie.getBedrag(),
                            dossier.isBetaald(mutatie),
                            saldo.verrekend(mutatie.getId()),
                            saldo.teBetalen(mutatie.getId()),
                            dossier.isVerwijderbaar(mutatie),
                            mutatie.isPrijswijziging(),
                            mutatie.getAangemaaktDoor(),
                            mutatie.getAangemaaktOp()))
                .toList();
    }

    private static Bedrag som(List<ListBetaalmutatieDto> mutaties) {
        return mutaties.stream().map(ListBetaalmutatieDto::bedrag).reduce(Bedrag.ZERO, Bedrag::plus);
    }

    /**
     * De handmatige betaalmutaties samen, betaald of niet: die komen bovenop de totaalprijs. Automatische mutaties
     * (prijswijziging) zitten al in de totaalprijs en tellen hier niet mee.
     */
    private static Bedrag handmatig(List<ListBetaalmutatieDto> mutaties) {
        return som(mutaties.stream().filter(mutatie -> !mutatie.prijswijziging()).toList());
    }

    @Override
    @Transactional
    public long createBetaalmutatie(UUID dossierId, CreateBetaalmutatieDto dto) {
        // Dezelfde lock als bij het betalen en indienen: het bedrag van een lopende betaling mag niet meer wijzigen
        HuwelijksDossierEntity dossier = lockDossier(dossierId);
        if (!dossier.getStatus().isBetaalmutatieToevoegenMogelijk(dossier.getKanaal())) {
            throw new BetaalmutatieNietMogelijkException("Een betaalmutatie kan niet bij een geannuleerd dossier, en "
                    + "bij een geïmporteerd dossier pas na het indienen.");
        }
        if (dossier.heeftLopendeRegistratieBetaling()) {
            throw new BetaalmutatieNietMogelijkException("Er loopt nog een online betaling waarvan de uitslag niet "
                    + "binnen is. Probeer het later opnieuw.");
        }
        String omschrijving = dto.omschrijving() == null ? "" : dto.omschrijving().strip();
        if (omschrijving.isEmpty() || omschrijving.length() > CreateBetaalmutatieDto.MAX_LENGTE_OMSCHRIJVING) {
            throw new BetaalmutatieNietMogelijkException("Vul een omschrijving in van hoogstens "
                    + CreateBetaalmutatieDto.MAX_LENGTE_OMSCHRIJVING + " tekens.");
        }
        if (dto.bedrag() == null || !dto.bedrag().isPositive()) {
            throw new BetaalmutatieNietMogelijkException("Het bedrag moet groter zijn dan nul.");
        }
        if (dto.bedrag().compareTo(CreateBetaalmutatieDto.MAX_BEDRAG) > 0) {
            throw new BetaalmutatieNietMogelijkException(
                    "Het bedrag mag hoogstens € " + CreateBetaalmutatieDto.MAX_BEDRAG.format() + " zijn.");
        }
        BetaalmutatieEntity mutatie = dossier.voegBetaalmutatieToe(omschrijving, dto.bedrag(), false, medewerker(),
                LocalDateTime.now(clock));
        dossierAdministrationRepository.flush();
        return mutatie.getId();
    }

    @Override
    @Transactional
    public void deleteBetaalmutatie(UUID dossierId, long betaalmutatieId) {
        try {
            lockDossier(dossierId).verwijderBetaalmutatie(betaalmutatieId);
        } catch (IllegalStateException e) {
            throw new BetaalmutatieNietMogelijkException(
                    "Deze betaalmutatie kan niet meer weg: er is al een betaling voor gestart.");
        }
    }

    @Override
    @Transactional
    public long createBaliebetaling(UUID dossierId, Bedrag getoondBedrag, CreateBaliebetalingDto dto) {
        HuwelijksDossierEntity dossier = lockDossier(dossierId);
        if (dossier.getStatus() != DossierStatus.CONCEPT) {
            throw new BaliebetalingNietMogelijkException("De aanvraag is al ingediend.");
        }
        DossierSamenvattingDto samenvatting = marriageIntakeService.findByDossierId(dossierId);
        if (!samenvatting.compleet()) {
            throw new BaliebetalingNietMogelijkException(
                    "Het dossier is nog niet compleet. Vul eerst aan wat ontbreekt.");
        }
        Bedrag bedrag = samenvatting.totaalMetMaatwerk();
        if (bedrag == null || !bedrag.isPositive()) {
            throw new BaliebetalingNietMogelijkException(
                    "Dit dossier kost niets. Het paar kan het zonder betalen indienen.");
        }
        if (dossier.heeftLopendeRegistratieBetaling()) {
            throw new BaliebetalingNietMogelijkException(
                    "Er loopt nog een online betaling waarvan de uitslag niet binnen is.");
        }
        controleerGetoondBedrag(getoondBedrag, bedrag);
        BetalingEntity betaling = dossier.registreerBaliebetaling(null, bedrag, medewerker(),
                betaalbewijs(dossier, dto), LocalDateTime.now(clock));
        dossierAdministrationRepository.flush();
        marriageIntakeService.dienIn(dossierId);
        return betaling.getId();
    }

    @Override
    @Transactional
    public long createBaliebetaling(UUID dossierId, long betaalmutatieId, Bedrag getoondBedrag,
                                    CreateBaliebetalingDto dto) {
        HuwelijksDossierEntity dossier = lockDossier(dossierId);
        if (!dossier.getStatus().isBetaalmutatieMogelijk()) {
            throw new BaliebetalingNietMogelijkException(
                    "Een betaalmutatie kan alleen bij een ingediend dossier dat nog niet is afgerond.");
        }
        BetaalmutatieEntity mutatie = dossier.getBetaalmutaties().stream()
                .filter(m -> m.getId() == betaalmutatieId)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Betaalmutatie " + betaalmutatieId + " hoort niet bij dossier " + dossierId));
        List<BetalingStatus> pogingen = dossier.getBetalingen().stream()
                // Op id: getBetaalmutatie() kan een Hibernate-proxy zijn
                .filter(betaling -> betaling.getBetaalmutatie() != null
                        && betaling.getBetaalmutatie().getId().equals(mutatie.getId()))
                .map(BetalingEntity::getStatus)
                .toList();
        if (pogingen.contains(BetalingStatus.GELUKT)) {
            throw new BaliebetalingNietMogelijkException("Deze betaalmutatie is al betaald.");
        }
        if (pogingen.contains(BetalingStatus.GESTART)) {
            throw new BaliebetalingNietMogelijkException(
                    "Er loopt nog een online betaling voor deze betaalmutatie waarvan de uitslag niet binnen is.");
        }
        Bedrag teBetalen = saldo(dossier).teBetalen(betaalmutatieId);
        if (!teBetalen.isPositive()) {
            throw new BaliebetalingNietMogelijkException(
                    "Deze betaalmutatie is verrekend met wat het paar te veel heeft betaald. Er hoeft niets betaald "
                            + "te worden.");
        }
        controleerGetoondBedrag(getoondBedrag, teBetalen);
        BetalingEntity betaling = dossier.registreerBaliebetaling(mutatie, teBetalen, medewerker(),
                betaalbewijs(dossier, dto), LocalDateTime.now(clock));
        dossierAdministrationRepository.flush();
        return betaling.getId();
    }

    /** Het paar betaalde wat de medewerker op het scherm zag; een ander bedrag mag niet als betaald worden vastgelegd. */
    private static void controleerGetoondBedrag(Bedrag getoond, Bedrag actueel) {
        if (!actueel.equals(getoond)) {
            throw new BaliebetalingNietMogelijkException("Het bedrag is intussen gewijzigd naar € " + actueel.format()
                    + ". De betaling is niet vastgelegd. Ga terug naar het dossier en controleer wat het paar moet "
                    + "betalen.");
        }
    }

    private DossierBestandEntity betaalbewijs(HuwelijksDossierEntity dossier, CreateBaliebetalingDto dto) {
        if (dto.bestandsnaam() == null || dto.betaalbewijs() == null) {
            throw new BestandNietToegestaanException("Voeg het betaalbewijs toe.");
        }
        return nieuwBestand(dossier, dto.bestandsnaam(), dto.betaalbewijs(), DossierBestandType.BETAALBEWIJS,
                DossierBijlageType.BETAALBEWIJS, null);
    }

    @Override
    @Transactional
    public UUID create(CreateBalieDossierDto dto) {
        if (dto.kanaal() != AanmaakKanaal.BALIE && dto.kanaal() != AanmaakKanaal.VIDEO) {
            throw new IllegalArgumentException("Een medewerker maakt een dossier aan via de balie of video");
        }
        PersonInfo persoon1 = controleerNieuwePartner(dto.bsnPartner1());
        String brpNaamPartner2 = controleerPartner2(dto.bsnPartner1(), dto.bsnPartner2(),
                dto.persoonsnummerPartner2(), dto.persoonsgegevensPartner2());

        String medewerker = medewerker();
        HuwelijksDossierEntity dossier = new HuwelijksDossierEntity(
                dossiernummerService.volgendDossiernummer(LocalDate.now(clock)), dto.kanaal(), medewerker);
        dossier.legWorkflowVast(DossierStatus.CONCEPT, null, medewerker, LocalDateTime.now(clock));
        MarriageTypeEntity type = huwelijkstype(dto.huwelijkstypeId());
        boolean groot = type.getSoort() == CeremonieSoort.GROOT;
        if (groot && dto.locatieId() == null) {
            throw new IllegalArgumentException("Kies een trouwlocatie voor een grote ceremonie");
        }
        if (!groot && dto.locatieId() != null) {
            throw new IllegalArgumentException("Kies alleen een locatie bij een grote ceremonie");
        }
        if (dto.taal() == null) {
            throw new IllegalArgumentException("Kies de taal van de ceremonie");
        }
        TrouwlocatieEntity locatie = dto.locatieId() == null
                ? locatieVoor(type)
                : locatieRepository.findById(dto.locatieId())
                        .orElseThrow(() -> new IllegalArgumentException("Trouwlocatie niet gevonden: " + dto.locatieId()));
        boolean vrijeLocatie = locatie != null && locatie.isVrijeLocatie();
        if (vrijeLocatie != (dto.vrijeTrouwlocatie() != null)) {
            throw new IllegalArgumentException(vrijeLocatie
                    ? "Vul de verplichte gegevens van de vrije trouwlocatie in"
                    : "Vul alleen gegevens van een vrije trouwlocatie in bij de vrije locatie");
        }
        dossier.wijzigCeremonie(dto.registratieType(), type, locatie);
        dossier.wijzigTaal(dto.taal());
        dossier.wijzigAantalBezoekers(dto.aantalBezoekers());
        if (vrijeLocatie) {
            dossier.kiesVrijeTrouwlocatie(locatie, dto.vrijeTrouwlocatie());
        }
        dossier.voegPartnerToe(dto.bsnPartner1(), persoon1.naam(), medewerker);
        voegPartner2Toe(dossier, dto.bsnPartner2(), brpNaamPartner2, dto.persoonsnummerPartner2(),
                dto.persoonsgegevensPartner2(), medewerker);
        return dossierAdministrationRepository.save(dossier).getUuid();
    }

    @Override
    @Transactional
    public long createPartner(UUID dossierId, CreatePartnerDto dto) {
        // De lock laat dit wachten op een partner die tegelijk de uitnodiging accepteert, en andersom
        HuwelijksDossierEntity dossier = lockDossier(dossierId);
        if (!dossier.getStatus().isPartnerToevoegenMogelijk()) {
            throw new DossierNietWijzigbaarException(dossierId, dossier.getStatus(),
                    Arrays.stream(DossierStatus.values())
                            .filter(DossierStatus::isPartnerToevoegenMogelijk)
                            .collect(Collectors.toSet()));
        }
        if (dossier.getPartners().size() != 1) {
            throw new PartnerToevoegenNietMogelijkException(dossierId, dossier.getPartners().size());
        }
        String brpNaam = controleerPartner2(dossier.getPartners().getFirst().getBsn(), dto.bsn(),
                dto.buitenlandsPersoonsnummer(), dto.persoonsgegevens());

        HuwelijksDossiersPartnerEntity partner = voegPartner2Toe(dossier, dto.bsn(), brpNaam,
                dto.buitenlandsPersoonsnummer(), dto.persoonsgegevens(),
                dto.identiteitGecontroleerd() ? medewerker() : null);
        if (!dto.identiteitGecontroleerd()) {
            partner.markeerIdentiteitNogControleren();
        }
        partner.setTelefoonnummer(dto.telefoonnummer());
        partner.setEmailadres(dto.emailadres());
        dossierAdministrationRepository.flush();
        return partner.getId();
    }

    /**
     * @return de naam uit de BRP, of {@code null} voor een partner zonder BSN
     */
    private String controleerPartner2(BurgerServiceNummer bsnPartner1, BurgerServiceNummer bsn,
                                      BuitenlandsPersoonsnummer persoonsnummer, PersoonsgegevensDto persoonsgegevens) {
        if ((bsn != null) == (persoonsnummer != null)) {
            throw new IllegalArgumentException("Partner 2 heeft óf een BSN, óf een buitenlands persoonsnummer");
        }
        if (bsn == null) {
            controleerPersoonsgegevens(persoonsgegevens);
            return null;
        }
        if (bsn.equals(bsnPartner1)) {
            throw new IllegalArgumentException("De partners moeten verschillende BSN's hebben");
        }
        return controleerNieuwePartner(bsn).naam();
    }

    private static HuwelijksDossiersPartnerEntity voegPartner2Toe(
            HuwelijksDossierEntity dossier, BurgerServiceNummer bsn, String brpNaam,
            BuitenlandsPersoonsnummer persoonsnummer, PersoonsgegevensDto persoonsgegevens,
            String identiteitGecontroleerdDoor) {
        if (bsn != null) {
            dossier.voegPartnerToe(bsn, brpNaam, identiteitGecontroleerdDoor);
            return dossier.getPartners().getLast();
        }
        HuwelijksDossiersPartnerEntity partner =
                dossier.voegPartnerZonderBsnToe(persoonsnummer, identiteitGecontroleerdDoor);
        neemPersoonsgegevensOver(partner, persoonsgegevens);
        return partner;
    }

    private PersonInfo controleerNieuwePartner(BurgerServiceNummer bsn) {
        PersonInfo persoon = personLookupService.findByBsn(bsn)
                .orElseThrow(() -> new PartnerNietInBrpException(bsn));
        if (dossierAdministrationRepository.existsByPartners_BsnAndStatusIn(bsn, DossierStatus.ACTIEVE_STATUSSEN)) {
            throw new PartnerHeeftAlDossierException(bsn);
        }
        return persoon;
    }

    private static void controleerPersoonsgegevens(PersoonsgegevensDto persoonsgegevens) {
        if (persoonsgegevens == null
                || isLeeg(persoonsgegevens.achternaam())
                || isLeeg(persoonsgegevens.voornamen())
                || persoonsgegevens.geboortedatum() == null) {
            throw new IllegalArgumentException(
                    "Van een partner zonder BSN zijn ten minste achternaam, voornamen en geboortedatum nodig");
        }
    }

    private static boolean isLeeg(String waarde) {
        return waarde == null || waarde.isBlank();
    }

    private static void neemPersoonsgegevensOver(HuwelijksDossiersPartnerEntity partner, PersoonsgegevensDto gegevens) {
        partner.setAchternaam(gegevens.achternaam());
        partner.setVoornamen(gegevens.voornamen());
        partner.setGeboortedatum(gegevens.geboortedatum());
        partner.setGeboorteplaats(gegevens.geboorteplaats());
        partner.setNationaliteit(gegevens.nationaliteit());
        partner.setBurgerlijkeStaat(gegevens.burgerlijkeStaat());
    }

    /**
     * De locatie die bij de ceremonie hoort; {@code null} wanneer de ceremonie op meerdere locaties kan.
     */
    private TrouwlocatieEntity locatieVoor(MarriageTypeEntity type) {
        return type.getLocation() != null ? type.getLocation().getLocatie() : null;
    }

    private MarriageTypeEntity huwelijkstype(long id) {
        return marriageTypeRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Huwelijkstype niet gevonden: " + id));
    }

    @Override
    @Transactional
    public boolean updateCeremonie(UUID dossierId, ChangeCeremonieDto dto) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        DossierSamenvattingDto voor = samenvattingVoorMeerprijs(dossier);
        MarriageTypeEntity type = huwelijkstype(dto.huwelijkstypeId());
        boolean groot = type.getSoort() == CeremonieSoort.GROOT;
        if (groot && dto.locatieId() == null) {
            throw new IllegalArgumentException("Kies een trouwlocatie voor een grote ceremonie");
        }
        if (!groot && dto.locatieId() != null) {
            throw new IllegalArgumentException("Kies alleen een locatie bij een grote ceremonie");
        }
        if (dto.taal() == null) {
            throw new IllegalArgumentException("Kies de taal van de ceremonie");
        }
        TrouwlocatieEntity locatie = dto.locatieId() == null
                ? locatieVoor(type)
                : locatieRepository.findById(dto.locatieId())
                        .orElseThrow(() -> new IllegalArgumentException("Trouwlocatie niet gevonden: " + dto.locatieId()));
        boolean vrijeLocatie = locatie != null && locatie.isVrijeLocatie();
        if (vrijeLocatie != (dto.vrijeTrouwlocatie() != null)) {
            throw new IllegalArgumentException(vrijeLocatie
                    ? "Vul de verplichte gegevens van de vrije trouwlocatie in"
                    : "Vul alleen gegevens van een vrije trouwlocatie in bij de vrije locatie");
        }
        dossier.wijzigCeremonie(dto.registratieType(), type, locatie);
        dossier.wijzigTaal(dto.taal());
        dossier.wijzigAantalBezoekers(dto.aantalBezoekers());
        if (vrijeLocatie) {
            dossier.kiesVrijeTrouwlocatie(locatie, dto.vrijeTrouwlocatie());
        }
        // Het slottarief hoort bij het tijdslot: zonder herboeken blijft het tarief van de oude ceremonie staan
        boolean afspraakBehouden = afspraakPlanningService.herboekNaCeremoniewijziging(dossierId);
        if (voor != null) {
            voegBetaalmutatieToeVoorMeerprijs(dossier, voor, marriageIntakeService.findByDossierId(dossierId),
                    "Ceremonie gewijzigd naar " + type.getSoort().getLabel().toLowerCase());
        }
        return afspraakBehouden;
    }

    /**
     * De samenvatting van vóór een wijziging, om de meerprijs te kunnen bepalen; {@code null} als het dossier geen
     * betaalmutaties kent (bijv. een concept), zodat de samenvatting dan niet voor niets wordt opgehaald.
     */
    private DossierSamenvattingDto samenvattingVoorMeerprijs(HuwelijksDossierEntity dossier) {
        return dossier.getStatus().isBetaalmutatieMogelijk()
                ? marriageIntakeService.findByDossierId(dossier.getUuid())
                : null;
    }

    /**
     * Wordt een ingediend dossier door een wijziging duurder, dan moet het paar het verschil nog betalen: dat wordt
     * een betaalmutatie. Wordt het goedkoper, dan valt dat onder crediteren, en dat gaat buiten Verbonden om; de
     * detailpagina waarschuwt de medewerker dan.
     */
    private void voegBetaalmutatieToeVoorMeerprijs(HuwelijksDossierEntity dossier, DossierSamenvattingDto voor,
                                                   DossierSamenvattingDto na, String omschrijving) {
        voegBetaalmutatieToe(dossier, totaal(na).minus(totaal(voor)), omschrijving);
    }

    private void voegBetaalmutatieToe(HuwelijksDossierEntity dossier, Bedrag meerprijs, String omschrijving) {
        if (meerprijs.isPositive()) {
            int max = CreateBetaalmutatieDto.MAX_LENGTE_OMSCHRIJVING;
            String kort = omschrijving.length() > max ? omschrijving.substring(0, max - 1) + "…" : omschrijving;
            dossier.voegBetaalmutatieToe(kort, meerprijs, true, medewerker(), LocalDateTime.now(clock));
        }
    }

    private static Bedrag totaal(DossierSamenvattingDto samenvatting) {
        return samenvatting.totalPrijs() != null ? samenvatting.totalPrijs() : Bedrag.ZERO;
    }

    /** De extra's die er door een wijziging bij zijn gekomen, voor de omschrijving van de betaalmutatie. */
    private static String nieuweExtras(DossierSamenvattingDto voor, DossierSamenvattingDto na) {
        Set<String> eerder = voor.extras().stream().map(SidebarExtraItemDto::naam).collect(Collectors.toSet());
        String nieuw = na.extras().stream()
                .filter(extra -> extra.prijs() != null && !eerder.contains(extra.naam()))
                .map(SidebarExtraItemDto::naam)
                .collect(Collectors.joining(", "));
        return nieuw.isEmpty() ? "Extra's gewijzigd" : nieuw;
    }

    @Override
    @Transactional
    public void keurVrijeTrouwlocatieGoed(UUID dossierId) {
        getDossier(dossierId).keurVrijeTrouwlocatieGoed();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocalTime> findBeschikbareTijden(UUID dossierId, LocalDate datum) {
        if (datum.isBefore(LocalDate.now(clock))) {
            return List.of();
        }
        return afspraakPlanningService.findBeschikbareTijden(dossierId, datum);
    }

    @Override
    @Transactional
    public void updateAfspraak(UUID dossierId, LocalDate datum, LocalTime startTijd) {
        LocalDate vandaag = LocalDate.now(clock);
        if (datum.isBefore(vandaag)) {
            throw new AfspraakInVerledenException(datum, vandaag);
        }
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        DossierSamenvattingDto voor = samenvattingVoorMeerprijs(dossier);
        // Vóór het boeken: vervalt de afspraak doordat de ceremonie wijzigt, dan telt het slottarief niet meer mee in
        // het totaal, terwijl het paar het wel al betaald heeft. Dat overschot gaat van de meerprijs af.
        Bedrag overschot = voor != null ? dossier.saldo(voor).overschot() : Bedrag.ZERO;
        afspraakPlanningService.boekAfspraak(dossierId, datum, startTijd);
        if (voor != null) {
            voegBetaalmutatieToe(dossier, totaal(marriageIntakeService.findByDossierId(dossierId))
                            .minus(totaal(voor).plus(overschot)),
                    "Afspraak verzet naar " + datum.format(DATUM) + " " + startTijd);
        }
    }

    @Override
    @Transactional
    public void updatePartner(UUID dossierId, ChangePartnerDto dto) {
        HuwelijksDossiersPartnerEntity partner = getPartner(getDossier(dossierId), dto.volgorde());
        if (partner.getVersie() != dto.versie()) {
            throw new OptimisticLockingFailureException("Gegevens van partner " + dto.volgorde() + " in dossier "
                    + dossierId + " zijn gewijzigd: versie " + partner.getVersie() + ", verwacht " + dto.versie());
        }
        partner.setGekozenAchternaam(dto.gekozenAchternaam());
        partner.setTelefoonnummer(dto.telefoonnummer());
        partner.setEmailadres(dto.emailadres());

        if (partner.getBsn() != null) {
            if (dto.buitenlandsPersoonsnummer() != null || dto.persoonsgegevens() != null) {
                throw new IllegalArgumentException("De persoonsgegevens van een partner met BSN komen uit de BRP");
            }
        } else {
            if (dto.buitenlandsPersoonsnummer() == null) {
                throw new IllegalArgumentException("Een partner zonder BSN heeft een buitenlands persoonsnummer nodig");
            }
            controleerPersoonsgegevens(dto.persoonsgegevens());
            partner.setBuitenlandsPersoonsnummer(dto.buitenlandsPersoonsnummer());
            neemPersoonsgegevensOver(partner, dto.persoonsgegevens());
        }
        if (dto.identiteitGecontroleerd() && partner.isIdentiteitNogControleren()) {
            partner.legIdentiteitscontroleVast(medewerker(), LocalDateTime.now(clock));
        }
        // Flush, zodat Hibernate de versie controleert binnen deze transactie
        dossierAdministrationRepository.flush();
    }

    @Override
    @Transactional
    public void updateGetuigen(UUID dossierId, List<ChangeGetuigeDto> getuigen) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        getuigenRepository.deleteByDossier_Id(dossier.getId());
        for (ChangeGetuigeDto dto : getuigen) {
            if (dto.isLeeg()) {
                continue;
            }
            GetuigeEntity entity = new GetuigeEntity(dossier, dto.volgnummer());
            entity.setNaam(dto.naam());
            entity.setVoornamen(dto.voornamen());
            entity.setAchternaam(dto.achternaam());
            entity.setGeboortedatum(dto.geboortedatum());
            entity.setPostcode(dto.postcode());
            entity.setWoonplaats(dto.woonplaats());
            entity.setLand(dto.land());
            entity.setBsn(dto.bsn());
            getuigenRepository.save(entity);
        }
    }

    private List<DetailGetuigeDto> getuigen(HuwelijksDossierEntity dossier) {
        return dossierAdministrationRepository.findGetuigen(dossier.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrouwboekjeKeuzeDto> findTrouwboekjes() {
        return marriageIntakeService.findActieveTrouwboekjes();
    }

    @Override
    @Transactional
    public void updateExtras(UUID dossierId, ChangeExtrasDto dto) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        DossierSamenvattingDto voor = samenvattingVoorMeerprijs(dossier);
        dossier.wijzigExtras(dto.ringenUitwisselen(), dto.muziek(), dto.trouwboekjeId() != null
                ? trouwboekjeRepository.findById(dto.trouwboekjeId()).orElse(null)
                : null, dto.internationaleAkte());

        // Bij een ingediend dossier ligt de prijs van de internationale akte vast op het tarief van de indieningsdatum
        if (dossier.getIngediendOp() != null) {
            dossier.setInternationaleAktePrijs(dossier.isInternationaleAkte()
                    ? InternationaleAkteTarief.prijsOp(dossier.getIngediendOp().toLocalDate())
                    : null);
        }
        if (voor != null) {
            DossierSamenvattingDto na = marriageIntakeService.findByDossierId(dossierId);
            voegBetaalmutatieToeVoorMeerprijs(dossier, voor, na, nieuweExtras(voor, na));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTijdslotVervallen(UUID dossierId) {
        return afspraakPlanningService.isTijdslotVervallen(dossierId);
    }

    @Override
    @Transactional
    public void dienIn(UUID dossierId) {
        // Eerst de lock: anders kan er tussen deze controle en het indienen nog maatwerk bij komen
        lockDossier(dossierId);
        Bedrag totaalPrijs = marriageIntakeService.findByDossierId(dossierId).totaalMetMaatwerk();
        if (totaalPrijs != null && totaalPrijs.isPositive()) {
            throw new IndienenZonderBetalingNietMogelijkException(
                    "Dit dossier kost geld. Het wordt ingediend zodra het paar online betaalt, of leg een betaling aan de balie vast.");
        }
        marriageIntakeService.dienIn(dossierId);
    }

    @Override
    @Transactional
    public void dienImportIn(UUID dossierId, boolean bevestigingsmail) {
        HuwelijksDossierEntity dossier = lockDossier(dossierId);
        if (dossier.getKanaal() != AanmaakKanaal.IMPORT) {
            throw new IllegalArgumentException("Dossier " + dossierId + " is niet geïmporteerd");
        }
        if (dossier.heeftLopendeRegistratieBetaling()) {
            throw new BetalingLooptAlException("Voor dossier " + dossierId + " loopt nog een online betaling");
        }
        if (bevestigingsmail) {
            marriageIntakeService.dienIn(dossierId);
        } else {
            marriageIntakeService.dienInZonderBevestigingsmail(dossierId);
        }
    }

    @Override
    @Transactional
    public void annuleer(UUID dossierId) {
        HuwelijksDossierEntity dossier = lockDossier(dossierId);
        if (!dossier.getStatus().isActief()) {
            throw new DossierNietWijzigbaarException(dossierId, dossier.getStatus(), DossierStatus.ACTIEVE_STATUSSEN);
        }
        workflowService.wijzigStatus(dossierId, DossierStatus.GEANNULEERD);
    }

    @Override
    @Transactional
    public long createBestand(UUID dossierId, CreateDossierBestandDto dto) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        if (dto.bijlageType() == DossierBijlageType.BETAALBEWIJS) {
            throw new IllegalArgumentException("Een betaalbewijs komt bij het dossier via het vastleggen van een betaling aan de balie.");
        }
        return nieuwBestand(dossier, dto.bestandsnaam(), dto.inhoud(), DossierBestandType.alleTypes(),
                dto.bijlageType(), dto.opmerking()).getId();
    }

    /**
     * Controleert het bestand en slaat het op bij het dossier, namens de ingelogde medewerker.
     *
     * @param toegestaan de soorten bestanden die hier mogen
     */
    private DossierBestandEntity nieuwBestand(HuwelijksDossierEntity dossier, String bestandsnaam, byte[] inhoud,
                                              Set<DossierBestandType> toegestaan, DossierBijlageType bijlageType,
                                              BijlageOpmerking opmerking) {
        String naam = schoonBestandsnaamOp(bestandsnaam);
        DossierBestandType type = DossierBestandType.vanBestandsnaam(naam)
                .filter(toegestaan::contains)
                .orElseThrow(() -> new BestandNietToegestaanException("Dit soort bestand is niet toegestaan. Toegestaan zijn: "
                        + String.join(", ", DossierBestandType.extensies(toegestaan)) + "."));
        if (inhoud.length == 0) {
            throw new BestandNietToegestaanException("Het bestand is leeg.");
        }
        if (inhoud.length > DossierBestandType.MAX_GROOTTE) {
            throw new BestandNietToegestaanException("Het bestand is groter dan "
                    + DossierBestandType.MAX_GROOTTE / (1024 * 1024) + " MB.");
        }
        if (!type.heeftGeldigeInhoud(inhoud)) {
            throw new BestandNietToegestaanException(
                    "De inhoud van het bestand past niet bij de extensie; het bestand is mogelijk beschadigd of hernoemd.");
        }
        if (bijlageType == null) {
            throw new IllegalArgumentException("Selecteer een type bijlage.");
        }
        return dossierBestandRepository.save(
                new DossierBestandEntity(dossier, naam, type, bijlageType, opmerking, inhoud, medewerker()));
    }

    /**
     * Alleen de naam zelf, zonder pad (sommige browsers sturen het volledige pad mee) en zonder stuurtekens.
     */
    private static String schoonBestandsnaamOp(String bestandsnaam) {
        String naam = bestandsnaam.substring(Math.max(bestandsnaam.lastIndexOf('/'), bestandsnaam.lastIndexOf('\\')) + 1)
                .replaceAll("\\p{Cntrl}", "")
                .strip();
        if (naam.length() > MAX_LENGTE_BESTANDSNAAM) {
            int punt = naam.lastIndexOf('.');
            String extensie = punt >= 0 ? naam.substring(punt) : "";
            naam = naam.substring(0, MAX_LENGTE_BESTANDSNAAM - extensie.length()) + extensie;
        }
        return naam;
    }

    @Override
    @Transactional
    public DossierBestandDto findBestand(UUID dossierId, long bestandId) {
        DossierBestandEntity bestand = getBestand(dossierId, bestandId);
        registreerInzage(dossierId, InzageActie.BESTAND_GEDOWNLOAD);
        return new DossierBestandDto(bestand.getBestandsnaam(), bestand.getBestandType(), bestand.getInhoud());
    }

    @Override
    @Transactional
    public void deleteBestand(UUID dossierId, long bestandId) {
        DossierBestandEntity bestand = getBestand(dossierId, bestandId);
        if (bestand.getBijlageType() == DossierBijlageType.BETAALBEWIJS) {
            throw new BestandNietToegestaanException("Een betaalbewijs kan niet worden verwijderd.");
        }
        dossierBestandRepository.delete(bestand);
    }

    @Override
    @Transactional
    public long createNotitie(UUID dossierId, CreateDossierNotitieDto dto) {
        String tekst = dto == null || dto.tekst() == null ? ""
                : dto.tekst().replace("\r\n", "\n").replace('\r', '\n').strip();
        if (tekst.isEmpty() || tekst.length() > CreateDossierNotitieDto.MAX_LENGTE) {
            throw new IllegalArgumentException(String.format(Locale.of("nl", "NL"),
                    "Vul een notitie in van hoogstens %,d tekens.", CreateDossierNotitieDto.MAX_LENGTE));
        }
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        AuthenticatedUser user = currentUserProvider.getCurrentUser();
        String gebruikersnaam = user.getUserId();
        DossierNotitieEntity notitie = new DossierNotitieEntity(
                dossier, tekst, gebruikersnaam, LocalDateTime.now(clock));
        return dossierNotitieRepository.save(notitie).getId();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListDossierNotitieDto> findNotities(UUID dossierId) {
        getDossier(dossierId);
        return dossierNotitieRepository.findByDossierUuidOrderByAangemaaktOpDescIdDesc(dossierId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListDossierMailDto> findMails(UUID dossierId) {
        getDossier(dossierId);
        return dossierAdministrationRepository.findMails(dossierId);
    }

    @Override
    @Transactional
    public DossierMailDto findMail(UUID dossierId, long mailId) {
        DossierMailEntity mail = getMail(dossierId, mailId);
        registreerInzage(dossierId, InzageActie.EMAIL_BEKEKEN);
        return new DossierMailDto(
                mail.getId(),
                mail.getType(),
                mail.getAfzender(),
                mail.getMedewerker(),
                mail.getOntvanger(),
                mail.getOnderwerp(),
                mail.getInhoud(),
                mail.getStatus(),
                mail.getAangemaaktOp(),
                mail.getVolgendePogingOp(),
                pogingen(mail));
    }

    @Override
    @Transactional(readOnly = true)
    public DossierMailVerzendingDto findMailVerzending(UUID dossierId, long mailId) {
        DossierMailEntity mail = getMail(dossierId, mailId);
        return new DossierMailVerzendingDto(mail.getStatus(), mail.getVolgendePogingOp(), pogingen(mail));
    }

    private DossierMailEntity getMail(UUID dossierId, long mailId) {
        return dossierMailRepository.findByIdAndDossier_Uuid(mailId, dossierId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "E-mail " + mailId + " hoort niet bij dossier " + dossierId));
    }

    private static List<DossierMailPogingDto> pogingen(DossierMailEntity mail) {
        return mail.getPogingen().stream()
                .map(poging -> new DossierMailPogingDto(
                        poging.getVolgnummer(), poging.getTijdstip(), poging.getStatus(), poging.getFoutmelding()))
                .toList();
    }

    private DossierBestandEntity getBestand(UUID dossierId, long bestandId) {
        return dossierBestandRepository.findByIdAndDossier_Id(bestandId, getDossier(dossierId).getId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Bestand " + bestandId + " hoort niet bij dossier " + dossierId));
    }

    private void registreerInzage(UUID dossierId, InzageActie actie) {
        dossierInzageRepository.save(new DossierInzageEntity(dossierId, medewerker(), actie));
    }

    private String medewerker() {
        return currentUserProvider.getCurrentUser().getUserId();
    }

    private HuwelijksDossierEntity getDossier(UUID dossierId) {
        return dossierAdministrationRepository.findByUuid(dossierId)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + dossierId));
    }

    private HuwelijksDossierEntity lockDossier(UUID dossierId) {
        entityManager.flush();
        HuwelijksDossierEntity dossier = dossierAdministrationRepository.lockByUuid(dossierId)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + dossierId));
        // Een dossier dat al in deze transactie was geladen, kan intussen zijn gewijzigd
        entityManager.refresh(dossier);
        return dossier;
    }

    private static HuwelijksDossiersPartnerEntity getPartner(HuwelijksDossierEntity dossier, int volgorde) {
        return dossier.getPartners().stream()
                .filter(p -> p.getVolgorde() == volgorde)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Dossier " + dossier.getUuid() + " heeft geen partner " + volgorde));
    }
}
