package nl.rotterdam.verbonden.core.features.trouwlijst_administration.application;

import nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.ListTrouwlijstDossierDto;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.TrouwlijstAfspraakDto;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.TrouwlijstPartnerDto;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.TrouwlijstPartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.TrouwlijstWeekDto;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.repository.TrouwlijstRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.identity.PersonInfo;
import nl.rotterdam.verbonden.core.identity.PersonLookupService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@Service
class TrouwlijstAdministrationServiceImpl implements TrouwlijstAdministrationService {

    private static final int AANTAL_WEKEN_VOORUIT = 52;
    /** De ceremonie staat vast: ze komt eraan, of de akte wordt of is gepasseerd. */
    private static final Set<DossierStatus> BEVESTIGDE_STATUSSEN = Set.of(DossierStatus.WACHT_OP_CEREMONIE,
            DossierStatus.AKTE_PASSEREN, DossierStatus.AKTE_GEPASSEERD);

    private final TrouwlijstRepository trouwlijstRepository;
    private final PersonLookupService personLookupService;
    private final TrouwlijstExcelExporter excelExporter = new TrouwlijstExcelExporter();
    private final Clock clock;

    TrouwlijstAdministrationServiceImpl(TrouwlijstRepository trouwlijstRepository,
                                        PersonLookupService personLookupService,
                                        Clock clock) {
        this.trouwlijstRepository = trouwlijstRepository;
        this.personLookupService = personLookupService;
        this.clock = clock;
    }

    @Override
    public List<TrouwlijstWeekDto> findWeken() {
        LocalDate vorigeWeek = LocalDate.now(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);
        return IntStream.rangeClosed(0, AANTAL_WEKEN_VOORUIT)
                .mapToObj(i -> vorigeWeek.plusWeeks(i))
                .map(maandag -> new TrouwlijstWeekDto(maandag, maandag.plusDays(6)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListTrouwlijstDossierDto> findBevestigdeDossiers(LocalDate van, LocalDate tot) {
        List<TrouwlijstAfspraakDto> afspraken =
                trouwlijstRepository.findByDatumBetweenAndStatusIn(van, tot, BEVESTIGDE_STATUSSEN);
        List<UUID> dossierIds = afspraken.stream().map(TrouwlijstAfspraakDto::dossierId).toList();
        Map<UUID, List<TrouwlijstPartnerDto>> partnersPerDossier = trouwlijstRepository
                .findPartnersByDossierIdIn(dossierIds).stream()
                .collect(Collectors.groupingBy(TrouwlijstPartnerGegevensDto::dossierId,
                        Collectors.mapping(this::toPartnerDto, Collectors.toUnmodifiableList())));
        return afspraken.stream()
                .map(afspraak -> toDto(afspraak, partnersPerDossier.getOrDefault(afspraak.dossierId(), List.of())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exporteer(LocalDate van, LocalDate tot) {
        return excelExporter.exporteer(findBevestigdeDossiers(van, tot));
    }

    private static ListTrouwlijstDossierDto toDto(TrouwlijstAfspraakDto afspraak, List<TrouwlijstPartnerDto> partners) {
        return new ListTrouwlijstDossierDto(
                afspraak.dossierId(),
                afspraak.datum(),
                afspraak.startTijd(),
                afspraak.locatie(),
                null,
                afspraak.registratieType(),
                afspraak.ceremonieSoort(),
                partners,
                afspraak.taal() != null ? afspraak.taal().getLabel() : null,
                afspraak.aantalBezoekers());
    }

    private TrouwlijstPartnerDto toPartnerDto(TrouwlijstPartnerGegevensDto partner) {
        return new TrouwlijstPartnerDto(naam(partner),
                partner.emailadres() != null ? partner.emailadres().getValue() : null,
                partner.telefoonnummer() != null ? partner.telefoonnummer().getValue() : null);
    }

    /**
     * De BRP wordt alleen bevraagd als bij het dossier geen naam is vastgelegd, zodat de lijst niet per partner op de
     * BRP wacht. Een geïmporteerde partner heeft de naam uit het importbestand totdat de BRP-naam is aangevuld.
     */
    private String naam(TrouwlijstPartnerGegevensDto partner) {
        if (partner.brpNaam() != null) {
            return partner.brpNaam();
        }
        String vastgelegdeNaam = Stream.of(partner.voornamen(), partner.achternaam())
                .filter(Objects::nonNull)
                .map(String::strip)
                .filter(naamdeel -> !naamdeel.isEmpty())
                .collect(Collectors.joining(" "));
        if (!vastgelegdeNaam.isEmpty() || partner.bsn() == null) {
            return vastgelegdeNaam;
        }
        return personLookupService.findByBsn(partner.bsn())
                .map(PersonInfo::naam)
                .orElse("Onbekend");
    }
}
