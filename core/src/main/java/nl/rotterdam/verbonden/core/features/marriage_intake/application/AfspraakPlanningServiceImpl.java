package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.config.PlanningConfig;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.location_administration.repository.BeschikbaarheidRepository;
import nl.rotterdam.verbonden.core.features.location_administration.repository.LocatieRepository;
import nl.rotterdam.verbonden.core.features.location_administration.repository.NietBeschikbareDagRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BezetTijdslot;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BeschikbareLocatiePlanningDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.AfspraakRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.DossierRepository;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.repository.MarriageTypeRepository;
import nl.rotterdam.verbonden.core.persistence.AfspraakEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import nl.rotterdam.verbonden.core.persistence.LocatieBeschikbaarheidEntity;
import nl.rotterdam.verbonden.core.persistence.MarriageTypeEntity;
import nl.rotterdam.verbonden.core.persistence.TrouwlocatieEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;

@Service
class AfspraakPlanningServiceImpl implements AfspraakPlanningService {

    /** Een beschikbaarheid die tot 23:59 loopt, loopt tot middernacht: het laatste tijdslot mag dan om 24:00 eindigen. */
    private static final LocalTime TOT_MIDDERNACHT = LocalTime.of(23, 59);

    private final DossierRepository dossierRepository;
    private final BeschikbaarheidRepository beschikbaarheidRepository;
    private final NietBeschikbareDagRepository nietBeschikbareDagRepository;
    private final LocatieRepository locatieRepository;
    private final MarriageTypeRepository marriageTypeRepository;
    private final AfspraakRepository afspraakRepository;
    private final PlanningConfig planningConfig;
    private final Clock clock;

    AfspraakPlanningServiceImpl(DossierRepository dossierRepository,
                                BeschikbaarheidRepository beschikbaarheidRepository,
                                NietBeschikbareDagRepository nietBeschikbareDagRepository,
                                LocatieRepository locatieRepository,
                                MarriageTypeRepository marriageTypeRepository,
                                AfspraakRepository afspraakRepository,
                                PlanningConfig planningConfig,
                                Clock clock) {
        this.dossierRepository = dossierRepository;
        this.beschikbaarheidRepository = beschikbaarheidRepository;
        this.nietBeschikbareDagRepository = nietBeschikbareDagRepository;
        this.locatieRepository = locatieRepository;
        this.marriageTypeRepository = marriageTypeRepository;
        this.afspraakRepository = afspraakRepository;
        this.planningConfig = planningConfig;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public LocalDate findEersteGelegenheid(long huwelijkstypeId) {
        LocalDate van = vroegsteDatum();
        LocalDate tot = laatsteDatum();
        MarriageTypeEntity type = marriageTypeRepository.findById(huwelijkstypeId)
                .orElseThrow(() -> new IllegalArgumentException("Huwelijkstype niet gevonden: " + huwelijkstypeId));
        Planning planning = laadPlanning(alleLocaties(type), type.getSoort(), van, tot, null);
        for (LocalDate datum = van; !datum.isAfter(tot); datum = datum.plusDays(1)) {
            if (!planning.vrijeTijden(datum).isEmpty()) {
                return datum;
            }
        }
        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<LocalDate> findBeschikbareDatums(UUID dossierId, YearMonth maand) {
        Set<LocalDate> beschikbaar = new HashSet<>();
        for (LocalDateTime slot : findBeschikbareSlots(dossierId, maand)) {
            beschikbaar.add(slot.toLocalDate());
        }
        return beschikbaar;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocalDateTime> findBeschikbareSlots(UUID dossierId, YearMonth maand) {
        LocalDate vroegste = vroegsteDatum();
        LocalDate laatste = laatsteDatum();
        LocalDate start = maand.atDay(1).isBefore(vroegste) ? vroegste : maand.atDay(1);
        LocalDate einde = maand.atEndOfMonth().isAfter(laatste) ? laatste : maand.atEndOfMonth();
        return vrijeSlotsTussen(getDossier(dossierId), start, einde);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocalDateTime> findAllBeschikbareSlots(UUID dossierId) {
        return vrijeSlotsTussen(getDossier(dossierId), vroegsteDatum(), laatsteDatum());
    }

    @Override
    @Transactional(readOnly = true)
    public BeschikbareLocatiePlanningDto findBeschikbareLocaties(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        AfspraakEntity afspraak = afspraakRepository.findFirstByDossier_Id(dossier.getId()).orElse(null);
        LocalDate van = afspraak == null ? vroegsteDatum() : afspraak.getDatum();
        LocalDate tot = afspraak == null ? laatsteDatum() : afspraak.getDatum();
        Planning planning = laadPlanning(alleLocaties(dossier.getHuwelijkstype()), dossier.getCeremonieSoort(),
                van, tot, dossier);
        Set<Long> locatieIds = new HashSet<>();
        Map<Long, Bedrag> prijzen = new HashMap<>();

        for (TrouwlocatieEntity locatie : planning.locaties()) {
            if (afspraak == null) {
                // Zonder gekozen tijdslot is de vrije locatie altijd te kiezen; een zaal alleen als die tijden heeft
                if (locatie.isVrijeLocatie() || planning.beschikbaarhedenPerLocatie().containsKey(locatie.getId())) {
                    locatieIds.add(locatie.getId());
                }
            } else if (planning.isVrij(locatie, afspraak.getDatum(), afspraak.getStartTijd())) {
                locatieIds.add(locatie.getId());
                planning.beschikbaarheidOp(locatie, afspraak.getDatum(), afspraak.getStartTijd())
                        .ifPresent(beschikbaarheid -> prijzen.put(locatie.getId(),
                                berekenLocatiePrijs(planning, locatie, afspraak.getDatum(), beschikbaarheid)));
            }
        }

        return new BeschikbareLocatiePlanningDto(locatieIds, prijzen);
    }

    @Override
    @Transactional
    public void verplaatsAfspraakNaarGekozenLocatie(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        afspraakRepository.findFirstByDossier_Id(dossier.getId()).ifPresent(afspraak -> {
            TrouwlocatieEntity locatie = dossier.getLocatie();
            if (locatie == null) {
                throw new IllegalStateException("Kies eerst een trouwlocatie");
            }

            LocalDate datum = afspraak.getDatum();
            LocalTime tijd = afspraak.getStartTijd();
            Planning planning = laadPlanning(List.of(locatie), dossier.getCeremonieSoort(), datum, datum, dossier);
            if (!planning.isVrij(locatie, datum, tijd)) {
                throw new IllegalStateException("De gekozen locatie is niet beschikbaar op het gekozen tijdstip");
            }

            LocatieBeschikbaarheidEntity beschikbaarheid = planning.beschikbaarheidOp(locatie, datum, tijd)
                    .orElseThrow();
            afspraak.setLocatie(locatie);
            afspraak.setEindTijd(tijd.plusMinutes(beschikbaarheid.getDuurInMinuten()));
            afspraak.setLocatiePrijs(berekenLocatiePrijs(planning, locatie, datum, beschikbaarheid));
        });
    }

    /** De eerste dag van de planningsperiode: eerder kan een burger geen datum kiezen. */
    private LocalDate vroegsteDatum() {
        return LocalDate.now(clock).plusDays(planningConfig.getVanafDagen());
    }

    /** De laatste dag van de planningsperiode. */
    private LocalDate laatsteDatum() {
        return LocalDate.now(clock).plusDays(planningConfig.getTotDagen());
    }

    private List<LocalDateTime> vrijeSlotsTussen(HuwelijksDossierEntity dossier, LocalDate start, LocalDate einde) {
        List<LocalDateTime> slots = new ArrayList<>();
        if (start.isAfter(einde)) {
            return slots;
        }
        Planning planning = laadPlanning(teKiezenLocaties(dossier), dossier.getCeremonieSoort(), start, einde, dossier);
        for (LocalDate datum = start; !datum.isAfter(einde); datum = datum.plusDays(1)) {
            LocalDate finalDatum = datum;
            planning.vrijeTijden(datum).forEach(tijd -> slots.add(LocalDateTime.of(finalDatum, tijd)));
        }
        return slots;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocalTime> findBeschikbareTijden(UUID dossierId, LocalDate datum) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        Planning planning = laadPlanning(teKiezenLocaties(dossier), dossier.getCeremonieSoort(), datum, datum, dossier);
        return new ArrayList<>(planning.vrijeTijden(datum));
    }

    @Override
    @Transactional
    public void boekAfspraak(UUID dossierId, LocalDate datum, LocalTime startTijd) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        Planning planning = laadPlanning(teKiezenLocaties(dossier), dossier.getCeremonieSoort(), datum, datum, dossier);

        // Een zaal gaat voor: de vrije locatie alleen als het paar die koos of als geen zaal vrij is
        List<TrouwlocatieEntity> zalenEerst = planning.locaties().stream()
                .sorted(Comparator.comparing(TrouwlocatieEntity::isVrijeLocatie))
                .toList();
        for (TrouwlocatieEntity locatie : zalenEerst) {
            if (!planning.isVrij(locatie, datum, startTijd)) {
                continue;
            }
            LocatieBeschikbaarheidEntity beschikbaarheid = planning.beschikbaarheidOp(locatie, datum, startTijd)
                    .orElseThrow();
            afspraakRepository.deleteByDossier_Id(dossier.getId());

            AfspraakEntity afspraak = new AfspraakEntity(dossier);
            afspraak.setLocatie(locatie);
            afspraak.setDatum(datum);
            afspraak.setStartTijd(startTijd);
            afspraak.setEindTijd(startTijd.plusMinutes(beschikbaarheid.getDuurInMinuten()));
            afspraak.setLocatiePrijs(berekenLocatiePrijs(planning, locatie, datum, beschikbaarheid));
            afspraakRepository.save(afspraak);
            return;
        }
        throw new IllegalStateException("Geen beschikbaar tijdslot gevonden voor " + datum + " " + startTijd);
    }

    @Override
    @Transactional
    public void verwijderAfspraak(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        afspraakRepository.deleteByDossier_Id(dossier.getId());
    }

    @Override
    @Transactional
    public boolean herboekNaCeremoniewijziging(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        Optional<AfspraakEntity> afspraak = afspraakRepository.findFirstByDossier_Id(dossier.getId());
        if (afspraak.isEmpty()) {
            return true;
        }
        try {
            boekAfspraak(dossierId, afspraak.get().getDatum(), afspraak.get().getStartTijd());
            return true;
        } catch (IllegalStateException e) {
            afspraakRepository.deleteByDossier_Id(dossier.getId());
            return false;
        }
    }

    private HuwelijksDossierEntity getDossier(UUID dossierId) {
        return dossierRepository.findByUuid(dossierId)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + dossierId));
    }

    /**
     * De locaties waar een ceremonie van dit huwelijkstype kan plaatsvinden. Bij een grote ceremonie hoort de vrije
     * locatie daar altijd bij, ook als het huwelijkstype aan één vaste locatie is gekoppeld.
     */
    private List<TrouwlocatieEntity> alleLocaties(MarriageTypeEntity type) {
        List<TrouwlocatieEntity> locaties = type.getLocation() != null
                ? List.of(type.getLocation().getLocatie())
                : locatieRepository.findAll();
        if (type.getSoort() != CeremonieSoort.GROOT || locaties.stream().anyMatch(TrouwlocatieEntity::isVrijeLocatie)) {
            return locaties;
        }
        List<TrouwlocatieEntity> metVrijeLocatie = new ArrayList<>(locaties);
        locatieRepository.findFirstByVrijeLocatieTrue().ifPresent(metVrijeLocatie::add);
        return metVrijeLocatie;
    }

    /**
     * De locaties waaruit het tijdslot van dit dossier komt: de gekozen locatie bij een grote ceremonie, anders alle
     * locaties van de ceremoniesoort.
     */
    private List<TrouwlocatieEntity> teKiezenLocaties(HuwelijksDossierEntity dossier) {
        if (dossier.getCeremonieSoort() == CeremonieSoort.GROOT && dossier.getLocatie() != null) {
            return List.of(dossier.getLocatie());
        }
        return alleLocaties(dossier.getHuwelijkstype());
    }

    /**
     * Haalt in drie queries alles op wat nodig is om de vrije tijdsloten van {@code locaties} van {@code van} tot en
     * met {@code tot} te bepalen, in plaats van een paar queries per dag. De afspraak van {@code eigenDossier}
     * (indien niet {@code null}) telt niet als bezet: dat dossier mag zijn eigen tijdslot opnieuw kiezen.
     */
    private Planning laadPlanning(List<TrouwlocatieEntity> locaties, CeremonieSoort ceremonieSoort,
                                  LocalDate van, LocalDate tot, HuwelijksDossierEntity eigenDossier) {
        if (locaties.isEmpty()) {
            return new Planning(locaties, Map.of(), Set.of(), Map.of());
        }
        List<Long> locatieIds = locaties.stream().map(TrouwlocatieEntity::getId).toList();

        Map<Long, List<LocatieBeschikbaarheidEntity>> beschikbaarhedenPerLocatie = beschikbaarheidRepository
                .findGeldigTussen(locatieIds, ceremonieSoort, van, tot).stream()
                .collect(groupingBy(b -> b.getLocatie().getId(), toUnmodifiableList()));
        Set<LocatieDatum> nietBeschikbaar = nietBeschikbareDagRepository
                .findByLocatie_IdInAndDatumBetween(locatieIds, van, tot).stream()
                .map(d -> new LocatieDatum(d.getLocatie().getId(), d.getDatum()))
                .collect(toUnmodifiableSet());
        // De afspraak van een geannuleerd dossier blijft bewaard, maar houdt het tijdslot niet bezet
        Map<LocatieDatum, Set<LocalTime>> bezet = afspraakRepository
                .findBezetteTijdsloten(locatieIds, van, tot, DossierStatus.ACTIEVE_STATUSSEN).stream()
                .filter(b -> eigenDossier == null || eigenDossier.getId() != b.dossierId())
                .collect(groupingBy(b -> new LocatieDatum(b.locatieId(), b.datum()),
                        mapping(BezetTijdslot::startTijd, toUnmodifiableSet())));

        return new Planning(locaties, beschikbaarhedenPerLocatie, nietBeschikbaar, bezet);
    }

    /**
     * De locatieprijs van het tijdslot. Een vrije locatie kost op zondag en op een feestdag het hoogste tarief van die
     * dag.
     */
    private static Bedrag berekenLocatiePrijs(Planning planning, TrouwlocatieEntity locatie, LocalDate datum,
                                               LocatieBeschikbaarheidEntity beschikbaarheid) {
        if (!locatie.isVrijeLocatie()) {
            return beschikbaarheid.getPrijs();
        }
        List<Bedrag> dagTarieven = planning.beschikbaarheden(locatie.getId(), datum).stream()
                .map(LocatieBeschikbaarheidEntity::getPrijs)
                .toList();
        return VrijeLocatieTarief.bepaal(datum, beschikbaarheid.getPrijs(), dagTarieven);
    }

    private static List<LocalTime> genereerSlots(LocatieBeschikbaarheidEntity beschikbaarheid) {
        List<LocalTime> slots = new ArrayList<>();
        int startMinuten = beschikbaarheid.getStartTijd().getHour() * 60
                + beschikbaarheid.getStartTijd().getMinute();
        int eindMinuten = beschikbaarheid.getEindTijd().getHour() * 60
                + beschikbaarheid.getEindTijd().getMinute();
        int duur = beschikbaarheid.getDuurInMinuten();
        for (int current = startMinuten;
             current + duur <= eindMinuten
                     || (beschikbaarheid.getEindTijd().equals(TOT_MIDDERNACHT) && current + duur == 24 * 60);
             current += duur) {
            slots.add(LocalTime.of((current / 60) % 24, current % 60));
        }
        return slots;
    }

    private record LocatieDatum(long locatieId, LocalDate datum) {
    }

    /**
     * Beschikbaarheden, niet-beschikbare dagen en bezette tijden van een aantal locaties in een periode, zoals
     * geladen door {@link #laadPlanning}.
     */
    private record Planning(List<TrouwlocatieEntity> locaties,
                            Map<Long, List<LocatieBeschikbaarheidEntity>> beschikbaarhedenPerLocatie,
                            Set<LocatieDatum> nietBeschikbaar,
                            Map<LocatieDatum, Set<LocalTime>> bezet) {

        Planning {
            locaties = List.copyOf(locaties);
            beschikbaarhedenPerLocatie = Map.copyOf(beschikbaarhedenPerLocatie);
            nietBeschikbaar = Set.copyOf(nietBeschikbaar);
            bezet = Map.copyOf(bezet);
        }

        /** De beschikbaarheden die op {@code datum} voor de locatie gelden, leeg op een niet-beschikbare dag. */
        List<LocatieBeschikbaarheidEntity> beschikbaarheden(long locatieId, LocalDate datum) {
            if (nietBeschikbaar.contains(new LocatieDatum(locatieId, datum))) {
                return List.of();
            }
            return beschikbaarhedenPerLocatie.getOrDefault(locatieId, List.of()).stream()
                    .filter(b -> b.getDagVanDeWeek() == datum.getDayOfWeek()
                            && !b.getIngangsdatum().isAfter(datum)
                            && !b.getEinddatum().isBefore(datum))
                    .toList();
        }

        /**
         * De beschikbaarheid waarin een ceremonie om {@code tijd} kan beginnen. Bij een zaal moet {@code tijd} een
         * tijdslot zijn; bij de vrije locatie mag elke tijd binnen een tijdvak, want het paar kiest zelf de locatie.
         */
        Optional<LocatieBeschikbaarheidEntity> beschikbaarheidOp(TrouwlocatieEntity locatie, LocalDate datum,
                                                                 LocalTime tijd) {
            return beschikbaarheden(locatie.getId(), datum).stream()
                    .filter(b -> locatie.isVrijeLocatie() ? valtBinnen(b, tijd) : genereerSlots(b).contains(tijd))
                    .findFirst();
        }

        boolean isVrij(TrouwlocatieEntity locatie, LocalDate datum, LocalTime tijd) {
            return !bezetteTijden(locatie, datum).contains(tijd)
                    && beschikbaarheidOp(locatie, datum, tijd).isPresent();
        }

        /**
         * De tijden waarop de locatie al geboekt is. De vrije locatie is nooit bezet: elk paar trouwt op een eigen
         * locatie, en de gemeente beoordeelt of er een trouwambtenaar beschikbaar is.
         */
        Set<LocalTime> bezetteTijden(TrouwlocatieEntity locatie, LocalDate datum) {
            if (locatie.isVrijeLocatie()) {
                return Set.of();
            }
            return bezet.getOrDefault(new LocatieDatum(locatie.getId(), datum), Set.of());
        }

        private static boolean valtBinnen(LocatieBeschikbaarheidEntity beschikbaarheid, LocalTime tijd) {
            return !tijd.isBefore(beschikbaarheid.getStartTijd())
                    && (tijd.isBefore(beschikbaarheid.getEindTijd())
                    || beschikbaarheid.getEindTijd().equals(TOT_MIDDERNACHT));
        }

        /** De vrije starttijden op {@code datum}, over alle locaties samen. */
        Set<LocalTime> vrijeTijden(LocalDate datum) {
            Set<LocalTime> vrij = new TreeSet<>();
            for (TrouwlocatieEntity locatie : locaties) {
                Set<LocalTime> bezetOpDatum = bezetteTijden(locatie, datum);
                for (LocatieBeschikbaarheidEntity b : beschikbaarheden(locatie.getId(), datum)) {
                    for (LocalTime slot : genereerSlots(b)) {
                        if (!bezetOpDatum.contains(slot)) {
                            vrij.add(slot);
                        }
                    }
                }
            }
            return vrij;
        }
    }
}
