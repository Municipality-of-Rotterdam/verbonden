package nl.rotterdam.verbonden.core.features.dossier_import.application;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierAdministrationRepository;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierNotitieRepository;
import nl.rotterdam.verbonden.core.features.dossier_import.application.ImportDossier.ImportGetuige;
import nl.rotterdam.verbonden.core.features.dossier_import.application.ImportDossier.ImportPartner;
import nl.rotterdam.verbonden.core.features.dossier_import.application.RijOmzetter.Beheerwaarden;
import nl.rotterdam.verbonden.core.features.dossier_import.application.RijOmzetter.Omgezet;
import nl.rotterdam.verbonden.core.features.dossier_import.application.XlsxLezer.Gelezen;
import nl.rotterdam.verbonden.core.features.dossier_import.application.XlsxLezer.GelezenRij;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerHuwelijkstype;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerLocatie;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerTrouwboekje;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.DossierImportResultaat;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.ImportRijResultaat;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.ImportRijResultaat.Uitkomst;
import nl.rotterdam.verbonden.core.features.dossier_import.repository.BeheerwaardenRepository;
import nl.rotterdam.verbonden.core.features.location_administration.repository.LocatieRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.AfspraakRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.GetuigenRepository;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.repository.MarriageTypeRepository;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.repository.TrouwboekjeRepository;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.persistence.AfspraakEntity;
import nl.rotterdam.verbonden.core.persistence.DossierNotitieEntity;
import nl.rotterdam.verbonden.core.persistence.GetuigeEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossiersPartnerEntity;
import nl.rotterdam.verbonden.core.persistence.MarriageTypeEntity;
import nl.rotterdam.verbonden.core.persistence.TrouwboekjeEntity;
import nl.rotterdam.verbonden.core.persistence.TrouwlocatieEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@Service
class DossierImportServiceImpl implements DossierImportService {

    private final DossierAdministrationRepository dossierRepository;
    private final AfspraakRepository afspraakRepository;
    private final GetuigenRepository getuigenRepository;
    private final DossierNotitieRepository notitieRepository;
    private final MarriageTypeRepository marriageTypeRepository;
    private final LocatieRepository locatieRepository;
    private final TrouwboekjeRepository trouwboekjeRepository;
    private final BeheerwaardenRepository beheerwaardenRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    DossierImportServiceImpl(DossierAdministrationRepository dossierRepository,
                             AfspraakRepository afspraakRepository,
                             GetuigenRepository getuigenRepository,
                             DossierNotitieRepository notitieRepository,
                             MarriageTypeRepository marriageTypeRepository,
                             LocatieRepository locatieRepository,
                             TrouwboekjeRepository trouwboekjeRepository,
                             BeheerwaardenRepository beheerwaardenRepository,
                             CurrentUserProvider currentUserProvider,
                             Clock clock) {
        this.dossierRepository = dossierRepository;
        this.afspraakRepository = afspraakRepository;
        this.getuigenRepository = getuigenRepository;
        this.notitieRepository = notitieRepository;
        this.marriageTypeRepository = marriageTypeRepository;
        this.locatieRepository = locatieRepository;
        this.trouwboekjeRepository = trouwboekjeRepository;
        this.beheerwaardenRepository = beheerwaardenRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] maakTemplate() {
        return TemplateMaker.maak(beheerwaardenRepository.findHuwelijkstypen(),
                beheerwaardenRepository.findLocaties().stream()
                        .filter(locatie -> !locatie.vrijeLocatie())
                        .toList(),
                beheerwaardenRepository.findTrouwboekjes());
    }

    @Override
    @Transactional(readOnly = true)
    public DossierImportResultaat controleer(byte[] xlsx) {
        return verwerk(xlsx, false);
    }

    @Override
    @Transactional
    public DossierImportResultaat importeer(byte[] xlsx) {
        return verwerk(xlsx, true);
    }

    private DossierImportResultaat verwerk(byte[] xlsx, boolean opslaan) {
        Gelezen gelezen = XlsxLezer.lees(xlsx);
        if (!gelezen.bestandsfouten().isEmpty()) {
            return new DossierImportResultaat(gelezen.bestandsfouten(), List.of(), false);
        }
        Beheer beheer = new Beheer(beheerwaardenRepository.findHuwelijkstypen(),
                beheerwaardenRepository.findLocaties(), beheerwaardenRepository.findTrouwboekjes());
        Beheerwaarden beheerwaarden = beheerwaarden(beheer);

        List<ImportRijResultaat> resultaten = new ArrayList<>();
        Map<Integer, ImportDossier> nieuw = new HashMap<>();
        Map<String, Integer> eerdereRij = new HashMap<>();
        for (GelezenRij rij : gelezen.rijen()) {
            String dossiernummer = rij.waarden().containsKey(Kolommen.DOSSIERNUMMER)
                    ? rij.waarden().get(Kolommen.DOSSIERNUMMER).tekst()
                    : null;
            if (isVoorbeeldrij(dossiernummer)) {
                resultaten.add(new ImportRijResultaat(rij.rij(), dossiernummer, Uitkomst.VOORBEELDRIJ, null,
                        List.of()));
                continue;
            }
            Omgezet omgezet = RijOmzetter.zetOm(beheerwaarden, rij);
            Optional<HuwelijksDossierEntity> bestaand = dossiernummer == null
                    ? Optional.empty()
                    : dossierRepository.findByDossiernummer(dossiernummer);
            Integer eerder = dossiernummer == null ? null : eerdereRij.putIfAbsent(dossiernummer, rij.rij());

            if (eerder != null) {
                resultaten.add(new ImportRijResultaat(rij.rij(), dossiernummer, Uitkomst.FOUT, null,
                        List.of("Dossiernummer: komt ook voor in rij " + eerder)));
            } else if (bestaand.isPresent()) {
                List<String> meldingen = omgezet.dossier() == null
                        ? List.of("De rij bevat fouten, daarom zijn de verschillen niet bepaald: "
                                + String.join("; ", omgezet.fouten()))
                        : verschillen(omgezet.dossier(), bestaand.get(), gelezen.kolommen());
                resultaten.add(new ImportRijResultaat(rij.rij(), dossiernummer, Uitkomst.BESTOND_AL,
                        bestaand.get().getUuid(), meldingen));
            } else if (omgezet.dossier() == null) {
                resultaten.add(new ImportRijResultaat(rij.rij(), dossiernummer, Uitkomst.FOUT, null,
                        omgezet.fouten()));
            } else {
                nieuw.put(rij.rij(), omgezet.dossier());
                resultaten.add(new ImportRijResultaat(rij.rij(), dossiernummer, Uitkomst.NIEUW, null,
                        omgezet.dossier().waarschuwingen()));
            }
        }

        boolean foutloos = resultaten.stream().noneMatch(rij -> rij.uitkomst() == Uitkomst.FOUT);
        if (!opslaan || !foutloos) {
            return new DossierImportResultaat(List.of(), resultaten, false);
        }
        String medewerker = currentUserProvider.getCurrentUser().getUserId();
        Ids ids = new Ids(
                idOpNaam(beheer.huwelijkstypen(), BeheerHuwelijkstype::titel, BeheerHuwelijkstype::id),
                idOpNaam(beheer.locaties(), BeheerLocatie::naam, BeheerLocatie::id),
                idOpNaam(beheer.trouwboekjes(), BeheerTrouwboekje::naam, BeheerTrouwboekje::id));
        List<ImportRijResultaat> opgeslagen = resultaten.stream()
                .map(rij -> rij.uitkomst() != Uitkomst.NIEUW ? rij
                        : new ImportRijResultaat(rij.rij(), rij.dossiernummer(), Uitkomst.NIEUW,
                                slaOp(nieuw.get(rij.rij()), ids, medewerker).getUuid(), rij.meldingen()))
                .toList();
        return new DossierImportResultaat(List.of(), opgeslagen, true);
    }

    /**
     * Of dit de voorbeeldrij uit de template is. Wie de template uploadt zonder die rij te verwijderen, importeert
     * het voorbeeld dan niet als echt dossier.
     */
    private static boolean isVoorbeeldrij(String dossiernummer) {
        return TemplateMaker.VOORBEELD_DOSSIERNUMMER.equalsIgnoreCase(dossiernummer);
    }

    private static Beheerwaarden beheerwaarden(Beheer beheer) {
        Map<String, Beheerwaarden.Huwelijkstype> huwelijkstypen = beheer.huwelijkstypen().stream()
                .collect(Collectors.toMap(type -> sleutel(type.titel()),
                        type -> new Beheerwaarden.Huwelijkstype(type.titel(), type.soort()),
                        (eerste, tweede) -> eerste));
        return new Beheerwaarden(huwelijkstypen,
                namen(beheer.locaties(), BeheerLocatie::naam),
                beheer.locaties().stream().filter(BeheerLocatie::vrijeLocatie)
                        .map(locatie -> sleutel(locatie.naam()))
                        .collect(Collectors.toSet()),
                namen(beheer.trouwboekjes(), BeheerTrouwboekje::naam));
    }

    /**
     * De huwelijkstypen, locaties en trouwboekjes in beheer.
     */
    private record Beheer(List<BeheerHuwelijkstype> huwelijkstypen,
                          List<BeheerLocatie> locaties,
                          List<BeheerTrouwboekje> trouwboekjes) {
    }

    /**
     * De ids van de huwelijkstypen, locaties en trouwboekjes op hun naam in beheer, om de nieuwe dossiers mee op te
     * slaan.
     */
    private record Ids(Map<String, Long> huwelijkstypen,
                       Map<String, Long> locaties,
                       Map<String, Long> trouwboekjes) {
    }

    private static <T> Map<String, String> namen(List<T> waarden, Function<T, String> naam) {
        return waarden.stream().map(naam)
                .collect(Collectors.toMap(DossierImportServiceImpl::sleutel, n -> n, (eerste, tweede) -> eerste));
    }

    private static <T> Map<String, Long> idOpNaam(List<T> waarden, Function<T, String> naam,
                                                  Function<T, Long> id) {
        return waarden.stream()
                .collect(Collectors.toMap(naam, id, (eerste, tweede) -> eerste));
    }

    /** Een verwijzing naar de entity met de naam {@code naam}, of {@code null} als die naam niet in beheer staat. */
    private static <T> T referentie(Map<String, Long> ids, String naam, Function<Long, T> referentie) {
        Long id = naam == null ? null : ids.get(naam);
        return id == null ? null : referentie.apply(id);
    }

    private static String sleutel(String naam) {
        return naam.toLowerCase(Locale.ROOT);
    }

    private HuwelijksDossierEntity slaOp(ImportDossier gegevens, Ids ids, String medewerker) {
        MarriageTypeEntity huwelijkstype = referentie(ids.huwelijkstypen(), gegevens.huwelijkstype(),
                marriageTypeRepository::getReferenceById);
        TrouwlocatieEntity locatie = referentie(ids.locaties(), gegevens.locatie(),
                locatieRepository::getReferenceById);
        TrouwboekjeEntity trouwboekje = referentie(ids.trouwboekjes(), gegevens.trouwboekje(),
                trouwboekjeRepository::getReferenceById);

        HuwelijksDossierEntity dossier = new HuwelijksDossierEntity(gegevens.dossiernummer(), AanmaakKanaal.IMPORT,
                medewerker);
        dossier.wijzigCeremonie(gegevens.registratieType(), huwelijkstype, locatie);
        dossier.wijzigTaal(gegevens.taal());
        if (gegevens.aantalBezoekers() != null) {
            dossier.wijzigAantalBezoekers(gegevens.aantalBezoekers());
        }
        dossier.wijzigExtras(gegevens.ringenUitwisselen(), gegevens.muziek(), trouwboekje,
                gegevens.internationaleAkte());
        dossier.markeerExtrasDoorlopen();
        dossier.setAangemaaktOp(gegevens.aangemaaktOp());
        // De status komt uit het andere systeem; de historie legt vast dat de import hem zette, met wie en wanneer
        dossier.legWorkflowVast(gegevens.status(), gegevens.behandelaar(), medewerker, LocalDateTime.now(clock));
        dossier.setIngediendOp(gegevens.ingediendOp());

        ImportPartner partner1 = gegevens.partners().getFirst();
        neemOver(dossier, partner1);
        ImportPartner partner2 = gegevens.partners().get(1);
        if (!partner2.isLeeg()) {
            neemOver(dossier, partner2);
        }
        dossierRepository.save(dossier);

        if (gegevens.datumTijdCeremonie() != null) {
            AfspraakEntity afspraak = new AfspraakEntity(dossier);
            afspraak.setLocatie(locatie);
            afspraak.setDatum(gegevens.datumTijdCeremonie().toLocalDate());
            afspraak.setStartTijd(gegevens.datumTijdCeremonie().toLocalTime());
            afspraak.setEindTijd(gegevens.datumTijdCeremonie().plusMinutes(gegevens.duurInMinuten()).toLocalTime());
            afspraakRepository.save(afspraak);
        }
        for (int index = 0; index < gegevens.getuigen().size(); index++) {
            ImportGetuige gegevensGetuige = gegevens.getuigen().get(index);
            if (gegevensGetuige == null) {
                continue;
            }
            GetuigeEntity getuige = new GetuigeEntity(dossier, index + 1);
            getuige.setNaam(gegevensGetuige.volledigeNaam());
            getuige.setVoornamen(gegevensGetuige.voornamen());
            getuige.setAchternaam(gegevensGetuige.achternaam());
            getuige.setGeboortedatum(gegevensGetuige.geboortedatum());
            getuige.setBsn(gegevensGetuige.bsn());
            getuige.setPostcode(gegevensGetuige.postcode());
            getuige.setWoonplaats(gegevensGetuige.woonplaats());
            getuige.setLand(gegevensGetuige.land());
            getuigenRepository.save(getuige);
        }
        LocalDateTime nu = LocalDateTime.now(clock);
        Stream.concat(gegevens.notities().stream().filter(Objects::nonNull), gegevens.waarschuwingen().stream())
                .forEach(tekst -> notitieRepository.save(new DossierNotitieEntity(dossier,
                        RijOmzetter.NOTITIE_VOORVOEGSEL + tekst, medewerker, nu)));
        return dossier;
    }

    /**
     * Voegt de partner toe zonder vast te leggen dat een medewerker de identiteit heeft gecontroleerd: dat is in het
     * oude systeem gebeurd. De naam uit de BRP vult Verbonden later aan, zoals bij elk dossier zonder BRP-naam.
     */
    private static void neemOver(HuwelijksDossierEntity dossier, ImportPartner gegevens) {
        HuwelijksDossiersPartnerEntity partner;
        if (gegevens.bsn() != null) {
            dossier.voegPartnerToe(gegevens.bsn(), null);
            partner = dossier.getPartners().getLast();
        } else {
            partner = dossier.voegPartnerZonderBsnToe(gegevens.buitenlandsPersoonsnummer(), null);
        }
        partner.setVoornamen(gegevens.voornamen());
        partner.setAchternaam(gegevens.achternaam());
        partner.setGeboortedatum(gegevens.geboortedatum());
        partner.setTelefoonnummer(gegevens.telefoonnummer());
        partner.setEmailadres(gegevens.emailadres());
    }

    /**
     * De kolommen uit het bestand waarin de rij verschilt van het bestaande dossier. Een notitie uit de rij verschilt
     * als het dossier geen geïmporteerde notitie met die tekst heeft; andere notities tellen niet mee.
     */
    private List<String> verschillen(ImportDossier rij, HuwelijksDossierEntity bestaand, List<Kolom> kolommen) {
        ImportDossier dossier = alsImportDossier(bestaand);
        Set<String> notities = notitieRepository.findByDossierUuidOrderByAangemaaktOpDescIdDesc(bestaand.getUuid())
                .stream()
                .map(ListDossierNotitieDto::tekst)
                .filter(tekst -> tekst.startsWith(RijOmzetter.NOTITIE_VOORVOEGSEL))
                .map(tekst -> tekst.substring(RijOmzetter.NOTITIE_VOORVOEGSEL.length()))
                .collect(Collectors.toCollection(HashSet::new));
        List<String> verschillend = Kolommen.ALLE.stream()
                .filter(kolommen::contains)
                .filter(kolom -> Kolommen.NOTITIES.contains(kolom)
                        ? kolom.waarde().apply(rij) != null && !notities.contains((String) kolom.waarde().apply(rij))
                        : !Objects.equals(kolom.waarde().apply(rij), kolom.waarde().apply(dossier)))
                .map(Kolom::kop)
                .toList();
        return verschillend.isEmpty() ? List.of() : List.of("Verschilt in: " + String.join(", ", verschillend));
    }

    private ImportDossier alsImportDossier(HuwelijksDossierEntity dossier) {
        Optional<AfspraakEntity> afspraak = afspraakRepository.findFirstByDossier_Id(dossier.getId());
        Map<Integer, DetailGetuigeDto> getuigen = dossierRepository.findGetuigen(dossier.getId()).stream()
                .collect(Collectors.toMap(DetailGetuigeDto::volgnummer, getuige -> getuige));
        List<ImportPartner> partners = IntStream.range(0, 2)
                .mapToObj(index -> index < dossier.getPartners().size()
                        ? alsImportPartner(dossier.getPartners().get(index))
                        : ImportPartner.LEEG)
                .toList();
        return new ImportDossier(
                dossier.getDossiernummer(),
                dossier.getRegistratieType(),
                dossier.getHuwelijkstype().getTitel(),
                dossier.getTaal(),
                dossier.getAantalBezoekers(),
                dossier.getStatus(),
                dossier.getBehandelaar(),
                dossier.getAangemaaktOp(),
                dossier.getIngediendOp(),
                dossier.getLocatie() == null ? null : dossier.getLocatie().getNaam(),
                afspraak.map(a -> a.getDatum().atTime(a.getStartTijd())).orElse(null),
                afspraak.map(a -> (int) Duration.between(a.getStartTijd(), a.getEindTijd()).toMinutes()).orElse(null),
                dossier.isRingenUitwisselen(),
                dossier.isMuziek(),
                dossier.getTrouwboekje() == null ? null : dossier.getTrouwboekje().getNaam(),
                dossier.isInternationaleAkte(),
                partners,
                IntStream.rangeClosed(1, ImportDossier.MAX_GETUIGEN)
                        .mapToObj(volgnummer -> alsImportGetuige(getuigen.get(volgnummer)))
                        .toList(),
                Collections.nCopies(ImportDossier.MAX_NOTITIES, null));
    }

    private static ImportPartner alsImportPartner(HuwelijksDossiersPartnerEntity partner) {
        return new ImportPartner(partner.getBsn(), partner.getBuitenlandsPersoonsnummer(), partner.getVoornamen(),
                partner.getAchternaam(), partner.getGeboortedatum(), partner.getTelefoonnummer(),
                partner.getEmailadres());
    }

    private static ImportGetuige alsImportGetuige(DetailGetuigeDto getuige) {
        if (getuige == null || getuige.naam() == null) {
            return null;
        }
        return new ImportGetuige(getuige.naam(), getuige.voornamen(), getuige.achternaam(),
                getuige.geboortedatum(), getuige.bsn(), getuige.postcode(), getuige.woonplaats(),
                getuige.land());
    }
}
