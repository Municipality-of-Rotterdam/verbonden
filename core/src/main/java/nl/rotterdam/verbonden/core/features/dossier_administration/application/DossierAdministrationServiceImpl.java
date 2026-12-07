package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.betaling_administration.application.BetalingAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BetaalmutatieNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import nl.rotterdam.verbonden.core.persistence.BetaalmutatieEntity;
import nl.rotterdam.verbonden.core.persistence.BetalingEntity;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BestandNietToegestaanException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeExtrasDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangePartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBalieDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailPartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierZoekResultaat;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerHeeftAlDossierException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerNietInBrpException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PersoonsgegevensDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierAdministrationRepository;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierBestandRepository;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierNotitieRepository;
import nl.rotterdam.verbonden.core.features.dossier_audit.application.DossierAuditService;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditDetails;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditWijzigingen;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.AfspraakRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.AfspraakPlanningService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietWijzigbaarException;
import nl.rotterdam.verbonden.core.domain.Bedrag;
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
import nl.rotterdam.verbonden.core.identity.PersonLookupService;
import nl.rotterdam.verbonden.core.persistence.AfspraakEntity;
import nl.rotterdam.verbonden.core.persistence.DossierBestandEntity;
import nl.rotterdam.verbonden.core.persistence.DossierMailEntity;
import nl.rotterdam.verbonden.core.persistence.DossierNotitieEntity;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailPogingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_mail.repository.DossierMailRepository;
import nl.rotterdam.verbonden.core.persistence.GetuigeEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossiersPartnerEntity;
import nl.rotterdam.verbonden.core.persistence.MarriageTypeEntity;
import nl.rotterdam.verbonden.core.persistence.TrouwlocatieEntity;
import nl.rotterdam.verbonden.core.persistence.VrijeTrouwlocatieEntity;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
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
    private final DossierAuditService dossierAuditService;
    private final AfspraakRepository afspraakRepository;
    private final DossierMailRepository dossierMailRepository;
    private final DossierNotitieRepository dossierNotitieRepository;
    private final GetuigenRepository getuigenRepository;
    private final MarriageTypeRepository marriageTypeRepository;
    private final LocatieRepository locatieRepository;
    private final TrouwboekjeRepository trouwboekjeRepository;
    private final MarriageIntakeService marriageIntakeService;
    private final AfspraakPlanningService afspraakPlanningService;
    private final PersonLookupService personLookupService;
    private final CurrentUserProvider currentUserProvider;
    private final BetalingAdministrationService betalingAdministrationService;
    private final Clock clock;

    DossierAdministrationServiceImpl(DossierAdministrationRepository dossierAdministrationRepository,
                                     DossierBestandRepository dossierBestandRepository,
                                     DossierAuditService dossierAuditService,
                                     AfspraakRepository afspraakRepository,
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
                                     Clock clock) {
        this.dossierAdministrationRepository = dossierAdministrationRepository;
        this.dossierBestandRepository = dossierBestandRepository;
        this.dossierAuditService = dossierAuditService;
        this.afspraakRepository = afspraakRepository;
        this.dossierMailRepository = dossierMailRepository;
        this.dossierNotitieRepository = dossierNotitieRepository;
        this.getuigenRepository = getuigenRepository;
        this.marriageTypeRepository = marriageTypeRepository;
        this.locatieRepository = locatieRepository;
        this.trouwboekjeRepository = trouwboekjeRepository;
        this.marriageIntakeService = marriageIntakeService;
        this.afspraakPlanningService = afspraakPlanningService;
        this.personLookupService = personLookupService;
        this.currentUserProvider = currentUserProvider;
        this.betalingAdministrationService = betalingAdministrationService;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ListDossierDto> search(String zoekterm, Pageable pageable) {
        return dossierAdministrationRepository.search(zoekterm == null ? "" : zoekterm, pageable)
                .map(resultaat -> new ListDossierDto(
                        resultaat.dossierId(),
                        naamPartner(resultaat.bsnPartner1(), resultaat.voornamenPartner1(),
                                resultaat.achternaamPartner1()),
                        naamPartner(resultaat.bsnPartner2(), resultaat.voornamenPartner2(),
                                resultaat.achternaamPartner2()),
                        resultaat.registratieType(),
                        resultaat.ceremonieSoort(),
                        resultaat.kanaal(),
                        resultaat.aangemaaktOp(),
                        resultaat.status(),
                        resultaat.ingediendOp()));
    }

    private String naamPartner(BurgerServiceNummer bsn, String voornamen, String achternaam) {
        if (bsn != null) {
            return personLookupService.findByBsn(bsn)
                    .map(persoon -> naam(persoon.voornamen(), persoon.achternaam()))
                    .orElse("Onbekend");
        }
        return naam(voornamen, achternaam);
    }

    private static String naam(String voornamen, String achternaam) {
        return java.util.stream.Stream.of(voornamen, achternaam)
                .filter(Objects::nonNull)
                .map(String::strip)
                .filter(naamdeel -> !naamdeel.isEmpty())
                .collect(java.util.stream.Collectors.joining(" "));
    }

    @Override
    @Transactional(readOnly = true)
    public long count(String zoekterm) {
        return dossierAdministrationRepository.countByZoekterm(zoekterm == null ? "" : zoekterm);
    }

    @Override
    @Transactional
    public DossierDetailDto findDetail(UUID dossierId) {
        return detail(dossierId, AuditActie.DOSSIER_BEKEKEN);
    }

    @Override
    @Transactional
    public DossierDetailDto exporteerDetail(UUID dossierId) {
        return detail(dossierId, AuditActie.DOSSIER_GEEXPORTEERD);
    }

    private DossierDetailDto detail(UUID dossierId, AuditActie actie) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        DossierSamenvattingDto samenvatting = marriageIntakeService.findByDossierId(dossierId);

        List<DetailPartnerDto> partners = marriageIntakeService.findPartnerGegevens(dossierId).stream()
                .map(gegevens -> {
                    HuwelijksDossiersPartnerEntity partner = getPartner(dossier, gegevens.volgorde());
                    return new DetailPartnerDto(gegevens,
                            partner.getIdentiteitGecontroleerdDoor(), partner.getIdentiteitGecontroleerdOp());
                })
                .toList();

        ChangeExtrasDto extraKeuzes = extras(dossier);

        dossierAuditService.registreer(dossierId, actie);

        return new DossierDetailDto(
                dossierId,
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
                samenvatting.prijs(),
                partners,
                getuigen(dossier),
                samenvatting.extras(),
                extraKeuzes,
                samenvatting.totalPrijs(),
                samenvatting.compleet(),
                dossierBestandRepository.findOverzichtByDossierId(dossier.getId()),
                betalingAdministrationService.findByDossierId(dossierId),
                betaalmutaties(dossier),
                teVeelBetaald(dossier, samenvatting));
    }

    /**
     * Wat er meer betaald of te betalen is dan het dossier kost. Het dossier kost de totaalprijs plus de handmatige
     * betaalmutaties; automatische mutaties (prijswijziging) zitten al in de totaalprijs.
     */
    private static Bedrag teVeelBetaald(HuwelijksDossierEntity dossier, DossierSamenvattingDto samenvatting) {
        if (!DossierStatus.BETAALMUTATIES_MOGELIJK.contains(dossier.getStatus())) {
            return null;
        }
        List<ListBetaalmutatieDto> mutaties = betaalmutaties(dossier);
        Bedrag betaald = dossier.getBetalingen().stream()
                .filter(betaling -> betaling.getStatus() == BetalingStatus.GELUKT)
                .map(BetalingEntity::getBedrag)
                .reduce(Bedrag.ZERO, Bedrag::plus);
        Bedrag open = som(mutaties.stream().filter(mutatie -> !mutatie.betaald()).toList());
        Bedrag handmatig = som(mutaties.stream().filter(mutatie -> !mutatie.prijswijziging()).toList());
        Bedrag teVeel = betaald.plus(open).minus(totaal(samenvatting).plus(handmatig));
        return teVeel.isPositive() ? teVeel : null;
    }

    private static List<ListBetaalmutatieDto> betaalmutaties(HuwelijksDossierEntity dossier) {
        return dossier.getBetaalmutaties().stream()
                .map(mutatie -> {
                    List<BetalingEntity> betalingen = dossier.getBetalingen().stream()
                            // Op id: getBetaalmutatie() kan een Hibernate-proxy zijn
                            .filter(betaling -> betaling.getBetaalmutatie() != null
                                    && betaling.getBetaalmutatie().getId().equals(mutatie.getId()))
                            .toList();
                    return new ListBetaalmutatieDto(
                            mutatie.getId(),
                            mutatie.getOmschrijving(),
                            mutatie.getBedrag(),
                            betalingen.stream().anyMatch(betaling -> betaling.getStatus() == BetalingStatus.GELUKT),
                            betalingen.isEmpty(),
                            mutatie.isPrijswijziging(),
                            mutatie.getAangemaaktDoor(),
                            mutatie.getAangemaaktOp());
                })
                .toList();
    }

    private static Bedrag som(List<ListBetaalmutatieDto> mutaties) {
        return mutaties.stream().map(ListBetaalmutatieDto::bedrag).reduce(Bedrag.ZERO, Bedrag::plus);
    }

    @Override
    @Transactional
    public long createBetaalmutatie(UUID dossierId, CreateBetaalmutatieDto dto) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        if (!DossierStatus.BETAALMUTATIES_MOGELIJK.contains(dossier.getStatus())) {
            throw new BetaalmutatieNietMogelijkException(
                    "Een betaalmutatie kan alleen bij een ingediend of geaccepteerd dossier.");
        }
        String omschrijving = dto.omschrijving() == null ? "" : dto.omschrijving().strip();
        if (omschrijving.isEmpty() || omschrijving.length() > CreateBetaalmutatieDto.MAX_LENGTE_OMSCHRIJVING) {
            throw new BetaalmutatieNietMogelijkException("Vul een omschrijving in van hoogstens "
                    + CreateBetaalmutatieDto.MAX_LENGTE_OMSCHRIJVING + " tekens.");
        }
        if (dto.bedrag() == null || !dto.bedrag().isPositive()) {
            throw new BetaalmutatieNietMogelijkException("Het bedrag moet groter zijn dan nul.");
        }
        BetaalmutatieEntity mutatie = dossier.voegBetaalmutatieToe(omschrijving, dto.bedrag(), false, medewerker(),
                LocalDateTime.now(clock));
        dossierAdministrationRepository.flush();
        dossierAuditService.registreer(dossierId, AuditActie.BETAALMUTATIE_TOEGEVOEGD, AuditDetails.vanId(mutatie.getId()));
        return mutatie.getId();
    }

    @Override
    @Transactional
    public void deleteBetaalmutatie(UUID dossierId, long betaalmutatieId) {
        try {
            getDossier(dossierId).verwijderBetaalmutatie(betaalmutatieId);
        } catch (IllegalStateException e) {
            throw new BetaalmutatieNietMogelijkException(
                    "Deze betaalmutatie kan niet meer weg: de burger heeft er al een betaling voor gestart.");
        }
        dossierAuditService.registreer(dossierId, AuditActie.BETAALMUTATIE_VERWIJDERD, AuditDetails.vanId(betaalmutatieId));
    }

    @Override
    @Transactional
    public UUID create(CreateBalieDossierDto dto) {
        if (dto.kanaal() == AanmaakKanaal.ONLINE) {
            throw new IllegalArgumentException("Een medewerker maakt een dossier aan via de balie of video, niet online");
        }
        controleerNieuwePartner(dto.bsnPartner1());
        boolean partner2HeeftBsn = dto.bsnPartner2() != null;
        if (partner2HeeftBsn == (dto.persoonsnummerPartner2() != null)) {
            throw new IllegalArgumentException("Partner 2 heeft óf een BSN, óf een buitenlands persoonsnummer");
        }
        if (partner2HeeftBsn) {
            if (dto.bsnPartner2().equals(dto.bsnPartner1())) {
                throw new IllegalArgumentException("De partners moeten verschillende BSN's hebben");
            }
            controleerNieuwePartner(dto.bsnPartner2());
        } else {
            controleerPersoonsgegevens(dto.persoonsgegevensPartner2());
        }

        String medewerker = medewerker();
        HuwelijksDossierEntity dossier = new HuwelijksDossierEntity(dto.kanaal(), medewerker);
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
        dossier.voegPartnerToe(dto.bsnPartner1(), medewerker);
        if (partner2HeeftBsn) {
            dossier.voegPartnerToe(dto.bsnPartner2(), medewerker);
        } else {
            HuwelijksDossiersPartnerEntity partner2 = dossier.voegPartnerZonderBsnToe(dto.persoonsnummerPartner2(), medewerker);
            neemPersoonsgegevensOver(partner2, dto.persoonsgegevensPartner2());
        }
        UUID dossierId = dossierAdministrationRepository.save(dossier).getUuid();
        dossierAuditService.registreer(dossierId, AuditActie.DOSSIER_AANGEMAAKT);
        return dossierId;
    }

    private void controleerNieuwePartner(BurgerServiceNummer bsn) {
        if (personLookupService.findByBsn(bsn).isEmpty()) {
            throw new PartnerNietInBrpException(bsn);
        }
        if (dossierAdministrationRepository.existsByPartners_BsnAndStatusIn(bsn, DossierStatus.ACTIEF)) {
            throw new PartnerHeeftAlDossierException(bsn);
        }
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
    public void updateCeremonie(UUID dossierId, ChangeCeremonieDto dto) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        Ceremonie ceremonieVoor = Ceremonie.van(dossier);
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
        if (voor != null) {
            voegBetaalmutatieToeVoorMeerprijs(dossier, voor, marriageIntakeService.findByDossierId(dossierId),
                    "Ceremonie gewijzigd naar " + type.getSoort().getLabel().toLowerCase());
        }
        dossierAuditService.registreer(dossierId, AuditActie.CEREMONIE_GEWIJZIGD,
                ceremonieVoor.wijzigingenNaar(Ceremonie.van(dossier)));
    }

    /** Wat de medewerker op de ceremoniepagina kan wijzigen, om voor het auditlog te vergelijken. */
    private record Ceremonie(RegistratieType registratieType, Long huwelijkstypeId, Long locatieId, CeremonieTaal taal,
                             Integer aantalBezoekers, List<Object> vrijeTrouwlocatie) {

        static Ceremonie van(HuwelijksDossierEntity dossier) {
            VrijeTrouwlocatieEntity vrij = dossier.getVrijeTrouwlocatie();
            return new Ceremonie(
                    dossier.getRegistratieType(),
                    dossier.getHuwelijkstype() == null ? null : dossier.getHuwelijkstype().getId(),
                    dossier.getLocatie() == null ? null : dossier.getLocatie().getId(),
                    dossier.getTaal(),
                    dossier.getAantalBezoekers(),
                    vrij == null ? null
                            : Arrays.asList(vrij.getNaam(), vrij.getAdres(), vrij.getTelefoonnummer(), vrij.getContactpersoon()));
        }

        AuditDetails wijzigingenNaar(Ceremonie na) {
            return new AuditWijzigingen()
                    .metWaarden("registratieType", registratieType, na.registratieType)
                    .metWaarden("huwelijkstypeId", huwelijkstypeId, na.huwelijkstypeId)
                    .metWaarden("locatieId", locatieId, na.locatieId)
                    .metWaarden("taal", taal, na.taal)
                    .metWaarden("aantalBezoekers", aantalBezoekers, na.aantalBezoekers)
                    // Kan het adres van het paar of van familie zijn
                    .zonderWaarden("vrijeTrouwlocatie", vrijeTrouwlocatie, na.vrijeTrouwlocatie)
                    .details();
        }
    }

    /**
     * De samenvatting van vóór een wijziging, om de meerprijs te kunnen bepalen; {@code null} als het dossier geen
     * betaalmutaties kent (bijv. een concept), zodat de samenvatting dan niet voor niets wordt opgehaald.
     */
    private DossierSamenvattingDto samenvattingVoorMeerprijs(HuwelijksDossierEntity dossier) {
        return DossierStatus.BETAALMUTATIES_MOGELIJK.contains(dossier.getStatus())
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
        Bedrag meerprijs = totaal(na).minus(totaal(voor));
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
        dossierAuditService.registreer(dossierId, AuditActie.VRIJE_TROUWLOCATIE_GOEDGEKEURD);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocalTime> findBeschikbareTijden(UUID dossierId, LocalDate datum) {
        return afspraakPlanningService.findBeschikbareTijden(dossierId, datum);
    }

    @Override
    @Transactional
    public void updateAfspraak(UUID dossierId, LocalDate datum, LocalTime startTijd) {
        Optional<AfspraakEntity> afspraakVoor = afspraakRepository.findFirstByDossier_Uuid(dossierId);
        LocalDate datumVoor = afspraakVoor.map(AfspraakEntity::getDatum).orElse(null);
        LocalTime startTijdVoor = afspraakVoor.map(AfspraakEntity::getStartTijd).orElse(null);
        afspraakPlanningService.boekAfspraak(dossierId, datum, startTijd);
        dossierAuditService.registreer(dossierId, AuditActie.AFSPRAAK_GEWIJZIGD, new AuditWijzigingen()
                .metWaarden("datum", datumVoor, datum)
                .metWaarden("startTijd", startTijdVoor, startTijd)
                .details());
    }

    @Override
    @Transactional
    public void updatePartner(UUID dossierId, ChangePartnerDto dto) {
        HuwelijksDossiersPartnerEntity partner = getPartner(getDossier(dossierId), dto.volgorde());
        Map<String, Object> gegevensVoor = gegevens(partner);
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
        // Flush, zodat Hibernate de versie controleert binnen deze transactie
        dossierAdministrationRepository.flush();
        dossierAuditService.registreer(dossierId, AuditActie.PARTNER_GEWIJZIGD,
                zonderWaarden("partner" + dto.volgorde() + ".", gegevensVoor, gegevens(partner)));
    }

    /** De gegevens die een medewerker van een partner kan wijzigen; allemaal persoonsgegevens. */
    private static Map<String, Object> gegevens(HuwelijksDossiersPartnerEntity partner) {
        Map<String, Object> gegevens = new LinkedHashMap<>();
        gegevens.put("gekozenAchternaam", partner.getGekozenAchternaam());
        gegevens.put("telefoonnummer", partner.getTelefoonnummer());
        gegevens.put("emailadres", partner.getEmailadres());
        gegevens.put("buitenlandsPersoonsnummer", partner.getBuitenlandsPersoonsnummer());
        gegevens.put("achternaam", partner.getAchternaam());
        gegevens.put("voornamen", partner.getVoornamen());
        gegevens.put("geboortedatum", partner.getGeboortedatum());
        gegevens.put("geboorteplaats", partner.getGeboorteplaats());
        gegevens.put("nationaliteit", partner.getNationaliteit());
        gegevens.put("burgerlijkeStaat", partner.getBurgerlijkeStaat());
        return gegevens;
    }

    /**
     * Welke velden zijn gewijzigd, zonder de waarden: het gaat om persoonsgegevens. {@code voor} en {@code na}
     * hebben dezelfde sleutels.
     */
    private static AuditDetails zonderWaarden(String voorvoegsel, Map<String, Object> voor, Map<String, Object> na) {
        AuditWijzigingen wijzigingen = new AuditWijzigingen();
        voor.forEach((veld, oud) -> wijzigingen.zonderWaarden(voorvoegsel + veld, oud, na.get(veld)));
        return wijzigingen.details();
    }

    @Override
    @Transactional
    public void updateGetuigen(UUID dossierId, List<ChangeGetuigeDto> getuigen) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        List<DetailGetuigeDto> getuigenVoor = getuigen(dossier);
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
        dossierAuditService.registreer(dossierId, AuditActie.GETUIGEN_GEWIJZIGD,
                getuigenWijzigingen(getuigenVoor, getuigen(dossier)));
    }

    /** Per getuige welke velden zijn gewijzigd; een getuige die erbij komt of weggaat, wijzigt in alle velden. */
    private static AuditDetails getuigenWijzigingen(List<DetailGetuigeDto> voor, List<DetailGetuigeDto> na) {
        Set<Integer> volgnummers = new HashSet<>();
        voor.forEach(getuige -> volgnummers.add(getuige.volgnummer()));
        na.forEach(getuige -> volgnummers.add(getuige.volgnummer()));
        AuditWijzigingen wijzigingen = new AuditWijzigingen();
        volgnummers.stream().sorted().forEach(volgnummer -> {
            Map<String, Object> gegevensVoor = gegevens(getuige(voor, volgnummer));
            Map<String, Object> gegevensNa = gegevens(getuige(na, volgnummer));
            gegevensVoor.forEach((veld, oud) ->
                    wijzigingen.zonderWaarden("getuige" + volgnummer + "." + veld, oud, gegevensNa.get(veld)));
        });
        return wijzigingen.details();
    }

    private static DetailGetuigeDto getuige(List<DetailGetuigeDto> getuigen, int volgnummer) {
        return getuigen.stream().filter(getuige -> getuige.volgnummer() == volgnummer).findFirst().orElse(null);
    }

    /** De gegevens van een getuige; allemaal {@code null} als er geen getuige is. */
    private static Map<String, Object> gegevens(DetailGetuigeDto getuige) {
        Map<String, Object> gegevens = new LinkedHashMap<>();
        gegevens.put("naam", getuige == null ? null : getuige.naam());
        gegevens.put("voornamen", getuige == null ? null : getuige.voornamen());
        gegevens.put("achternaam", getuige == null ? null : getuige.achternaam());
        gegevens.put("geboortedatum", getuige == null ? null : getuige.geboortedatum());
        gegevens.put("postcode", getuige == null ? null : getuige.postcode());
        gegevens.put("woonplaats", getuige == null ? null : getuige.woonplaats());
        gegevens.put("land", getuige == null ? null : getuige.land());
        gegevens.put("bsn", getuige == null ? null : getuige.bsn());
        return gegevens;
    }

    private List<DetailGetuigeDto> getuigen(HuwelijksDossierEntity dossier) {
        return getuigenRepository.findByDossier_IdOrderByVolgnummer(dossier.getId()).stream()
                .map(g -> new DetailGetuigeDto(g.getVolgnummer(), g.getNaam(), g.getVoornamen(), g.getAchternaam(),
                        g.getGeboortedatum(), g.getPostcode(), g.getWoonplaats(), g.getLand(), g.getBsn()))
                .toList();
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
        ChangeExtrasDto extrasVoor = extras(dossier);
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
        ChangeExtrasDto extrasNa = extras(dossier);
        dossierAuditService.registreer(dossierId, AuditActie.EXTRAS_GEWIJZIGD, new AuditWijzigingen()
                .metWaarden("ringenUitwisselen", extrasVoor.ringenUitwisselen(), extrasNa.ringenUitwisselen())
                .metWaarden("muziek", extrasVoor.muziek(), extrasNa.muziek())
                .metWaarden("trouwboekjeId", extrasVoor.trouwboekjeId(), extrasNa.trouwboekjeId())
                .metWaarden("internationaleAkte", extrasVoor.internationaleAkte(), extrasNa.internationaleAkte())
                .details());
    }

    private static ChangeExtrasDto extras(HuwelijksDossierEntity dossier) {
        return new ChangeExtrasDto(
                dossier.isRingenUitwisselen(),
                dossier.isMuziek(),
                dossier.getTrouwboekje() != null ? dossier.getTrouwboekje().getId() : null,
                dossier.isInternationaleAkte());
    }

    @Override
    @Transactional
    public void dienIn(UUID dossierId) {
        marriageIntakeService.dienIn(dossierId);
        dossierAuditService.registreer(dossierId, AuditActie.DOSSIER_INGEDIEND);
    }

    @Override
    @Transactional
    public void accepteer(UUID dossierId) {
        beoordeel(dossierId, DossierStatus.GEACCEPTEERD);
        dossierAuditService.registreer(dossierId, AuditActie.DOSSIER_GEACCEPTEERD);
    }

    @Override
    @Transactional
    public void wijsAf(UUID dossierId) {
        beoordeel(dossierId, DossierStatus.AFGEWEZEN);
        dossierAuditService.registreer(dossierId, AuditActie.DOSSIER_AFGEWEZEN);
    }

    @Override
    @Transactional
    public void annuleer(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        if (!dossier.getStatus().isActief()) {
            throw new DossierNietWijzigbaarException(dossierId, dossier.getStatus(), DossierStatus.ACTIEF);
        }
        DossierStatus statusVoor = dossier.getStatus();
        dossier.setStatus(DossierStatus.GEANNULEERD);
        dossierAuditService.registreer(dossierId, AuditActie.DOSSIER_GEANNULEERD,
                new AuditWijzigingen().metWaarden("status", statusVoor, DossierStatus.GEANNULEERD).details());
    }

    private void beoordeel(UUID dossierId, DossierStatus nieuweStatus) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        if (dossier.getStatus() != DossierStatus.INGEDIEND) {
            throw new DossierNietWijzigbaarException(dossierId, dossier.getStatus(), DossierStatus.INGEDIEND);
        }
        dossier.setStatus(nieuweStatus);
    }

    @Override
    @Transactional
    public long createBestand(UUID dossierId, CreateDossierBestandDto dto) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        String bestandsnaam = schoonBestandsnaamOp(dto.bestandsnaam());
        DossierBestandType type = DossierBestandType.vanBestandsnaam(bestandsnaam)
                .orElseThrow(() -> new BestandNietToegestaanException("Dit soort bestand is niet toegestaan. Toegestaan zijn: "
                        + String.join(", ", DossierBestandType.alleExtensies()) + "."));
        if (dto.inhoud().length == 0) {
            throw new BestandNietToegestaanException("Het bestand is leeg.");
        }
        if (dto.inhoud().length > DossierBestandType.MAX_GROOTTE) {
            throw new BestandNietToegestaanException("Het bestand is groter dan "
                    + DossierBestandType.MAX_GROOTTE / (1024 * 1024) + " MB.");
        }
        if (!type.heeftGeldigeInhoud(dto.inhoud())) {
            throw new BestandNietToegestaanException(
                    "De inhoud van het bestand past niet bij de extensie; het bestand is mogelijk beschadigd of hernoemd.");
        }
        if (dto.bijlageType() == null) {
            throw new IllegalArgumentException("Selecteer een type bijlage.");
        }
        DossierBestandEntity bestand = new DossierBestandEntity(dossier, bestandsnaam, type, dto.bijlageType(),
                dto.opmerking(), dto.inhoud(), medewerker());
        long bestandId = dossierBestandRepository.save(bestand).getId();
        dossierAuditService.registreer(dossierId, AuditActie.BESTAND_TOEGEVOEGD, AuditDetails.vanId(bestandId));
        return bestandId;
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
        dossierAuditService.registreer(dossierId, AuditActie.BESTAND_GEDOWNLOAD, AuditDetails.vanId(bestandId));
        return new DossierBestandDto(bestand.getBestandsnaam(), bestand.getBestandType(), bestand.getInhoud());
    }

    @Override
    @Transactional
    public void deleteBestand(UUID dossierId, long bestandId) {
        dossierBestandRepository.delete(getBestand(dossierId, bestandId));
        dossierAuditService.registreer(dossierId, AuditActie.BESTAND_VERWIJDERD, AuditDetails.vanId(bestandId));
    }

    @Override
    @Transactional
    public long createNotitie(UUID dossierId, CreateDossierNotitieDto dto) {
        String tekst = dto == null || dto.tekst() == null ? ""
                : dto.tekst().replace("\r\n", "\n").replace('\r', '\n').strip();
        if (tekst.isEmpty() || tekst.length() > CreateDossierNotitieDto.MAX_LENGTE) {
            throw new IllegalArgumentException("Vul een notitie in van hoogstens "
                    + CreateDossierNotitieDto.MAX_LENGTE + " tekens.");
        }
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        AuthenticatedUser user = currentUserProvider.getCurrentUser();
        String gebruikersnaam = user.getUserId();
        DossierNotitieEntity notitie = new DossierNotitieEntity(
                dossier, tekst, gebruikersnaam, LocalDateTime.now(clock));
        long notitieId = dossierNotitieRepository.save(notitie).getId();
        dossierAuditService.registreer(dossierId, AuditActie.NOTITIE_TOEGEVOEGD, AuditDetails.vanId(notitieId));
        return notitieId;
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
        return dossierMailRepository.findByDossier_UuidOrderByAangemaaktOpDescIdDesc(dossierId).stream()
                .map(mail -> new ListDossierMailDto(
                        mail.getId(),
                        mail.getType(),
                        mail.getOnderwerp(),
                        mail.getOntvanger(),
                        mail.getStatus(),
                        mail.getAangemaaktOp(),
                        mail.getPogingen().size(),
                        mail.getPogingen().isEmpty() ? null : mail.getPogingen().getLast().getTijdstip(),
                        mail.getVolgendePogingOp()))
                .toList();
    }

    @Override
    @Transactional
    public DossierMailDto findMail(UUID dossierId, long mailId) {
        DossierMailEntity mail = dossierMailRepository.findByIdAndDossier_Uuid(mailId, dossierId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "E-mail " + mailId + " hoort niet bij dossier " + dossierId));
        dossierAuditService.registreer(dossierId, AuditActie.EMAIL_BEKEKEN, AuditDetails.vanId(mailId));
        return new DossierMailDto(
                mail.getId(),
                mail.getType(),
                mail.getAfzender(),
                mail.getOntvanger(),
                mail.getOnderwerp(),
                mail.getInhoud(),
                mail.getStatus(),
                mail.getAangemaaktOp(),
                mail.getVolgendePogingOp(),
                mail.getPogingen().stream()
                        .map(poging -> new DossierMailPogingDto(
                                poging.getVolgnummer(), poging.getTijdstip(), poging.getStatus(), poging.getFoutmelding()))
                        .toList());
    }

    private DossierBestandEntity getBestand(UUID dossierId, long bestandId) {
        return dossierBestandRepository.findByIdAndDossier_Id(bestandId, getDossier(dossierId).getId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Bestand " + bestandId + " hoort niet bij dossier " + dossierId));
    }

    private String medewerker() {
        return currentUserProvider.getCurrentUser().getUserId();
    }

    private HuwelijksDossierEntity getDossier(UUID dossierId) {
        return dossierAdministrationRepository.findByUuid(dossierId)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + dossierId));
    }

    private static HuwelijksDossiersPartnerEntity getPartner(HuwelijksDossierEntity dossier, int volgorde) {
        return dossier.getPartners().stream()
                .filter(p -> p.getVolgorde() == volgorde)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Dossier " + dossier.getUuid() + " heeft geen partner " + volgorde));
    }
}
