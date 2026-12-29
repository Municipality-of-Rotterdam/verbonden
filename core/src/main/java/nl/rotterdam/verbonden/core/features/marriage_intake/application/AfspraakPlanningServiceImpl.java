package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.config.PlanningConfig;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.location_administration.repository.LocatieRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BezetTijdslot;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BeschikbareLocatiePlanningDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.LocatieDatum;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PlanningBeschikbaarheid;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PlanningLocatie;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TijdslotNietBeschikbaarException;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.AfspraakRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.DossierRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.PlanningRepository;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.repository.MarriageTypeRepository;
import nl.rotterdam.verbonden.core.persistence.AfspraakEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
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

    /** Onderscheidt de lock op een dag van andere advisory locks in dezelfde database. */
    private static final int LOCK_TIJDSLOT_BOEKEN = 1;

    private final DossierRepository dossierRepository;
    private final PlanningRepository planningRepository;
    private final LocatieRepository locatieRepository;
    private final MarriageTypeRepository marriageTypeRepository;
    private final AfspraakRepository afspraakRepository;
    private final PlanningConfig planningConfig;
    private final Clock clock;

    AfspraakPlanningServiceImpl(DossierRepository dossierRepository,
                                PlanningRepository planningRepository,
                                LocatieRepository locatieRepository,
                                MarriageTypeRepository marriageTypeRepository,
                                AfspraakRepository afspraakRepository,
                                PlanningConfig planningConfig,
                                Clock clock) {
        this.dossierRepository = dossierRepository;
        this.planningRepository = planningRepository;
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

        for (PlanningLocatie locatie : planning.locaties()) {
            if (afspraak == null) {
                // Zonder gekozen tijdslot is de vrije locatie altijd te kiezen; een zaal alleen als die tijden heeft
                if (locatie.vrijeLocatie() || planning.beschikbaarhedenPerLocatie().containsKey(locatie.id())) {
                    locatieIds.add(locatie.id());
                }
            } else if (planning.isVrij(locatie, afspraak.getDatum(), afspraak.getStartTijd())) {
                locatieIds.add(locatie.id());
                planning.beschikbaarheidOp(locatie, afspraak.getDatum(), afspraak.getStartTijd())
                        .ifPresent(beschikbaarheid -> prijzen.put(locatie.id(),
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
            PlanningLocatie planningLocatie = alsPlanningLocatie(locatie);
            lockDag(datum);
            Planning planning = laadPlanning(List.of(planningLocatie), dossier.getCeremonieSoort(), datum, datum,
                    dossier);
            if (!planning.isVrij(planningLocatie, datum, tijd)) {
                throw new TijdslotNietBeschikbaarException("De gekozen locatie is niet beschikbaar op het gekozen tijdstip");
            }

            PlanningBeschikbaarheid beschikbaarheid = planning.beschikbaarheidOp(planningLocatie, datum, tijd)
                    .orElseThrow();
            afspraak.setLocatie(locatie);
            afspraak.setEindTijd(tijd.plusMinutes(beschikbaarheid.duurInMinuten()));
            afspraak.setLocatiePrijs(berekenLocatiePrijs(planning, planningLocatie, datum, beschikbaarheid));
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
        lockDag(datum);
        Planning planning = laadPlanning(teKiezenLocaties(dossier), dossier.getCeremonieSoort(), datum, datum, dossier);

        // Een zaal gaat voor: de vrije locatie alleen als het paar die koos of als geen zaal vrij is
        List<PlanningLocatie> zalenEerst = planning.locaties().stream()
                .sorted(Comparator.comparing(PlanningLocatie::vrijeLocatie))
                .toList();
        for (PlanningLocatie locatie : zalenEerst) {
            if (!planning.isVrij(locatie, datum, startTijd)) {
                continue;
            }
            PlanningBeschikbaarheid beschikbaarheid = planning.beschikbaarheidOp(locatie, datum, startTijd)
                    .orElseThrow();
            afspraakRepository.deleteByDossier_Id(dossier.getId());

            AfspraakEntity afspraak = new AfspraakEntity(dossier);
            afspraak.setLocatie(locatieRepository.getReferenceById(locatie.id()));
            afspraak.setDatum(datum);
            afspraak.setStartTijd(startTijd);
            afspraak.setEindTijd(startTijd.plusMinutes(beschikbaarheid.duurInMinuten()));
            afspraak.setLocatiePrijs(berekenLocatiePrijs(planning, locatie, datum, beschikbaarheid));
            afspraakRepository.save(afspraak);
            return;
        }
        throw new TijdslotNietBeschikbaarException(
                "Geen beschikbaar tijdslot gevonden voor " + datum + " " + startTijd);
    }

    /** Vóór het laden van de planning: anders ziet deze boeking een gelijktijdige boeking op die dag niet. */
    private void lockDag(LocalDate datum) {
        planningRepository.lockDag(LOCK_TIJDSLOT_BOEKEN, Math.toIntExact(datum.toEpochDay()));
    }

    @Override
    @Transactional
    public void verwijderAfspraak(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        afspraakRepository.deleteByDossier_Id(dossier.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTijdslotVervallen(UUID dossierId) {
        HuwelijksDossierEntity dossier = getDossier(dossierId);
        AfspraakEntity afspraak = afspraakRepository.findFirstByDossier_Id(dossier.getId()).orElse(null);
        if (afspraak == null || dossier.getKanaal() == AanmaakKanaal.IMPORT) {
            return false;
        }
        LocalDate datum = afspraak.getDatum();
        LocalTime tijd = afspraak.getStartTijd();
        if (!LocalDateTime.of(datum, tijd).isAfter(LocalDateTime.now(clock))) {
            return true;
        }
        PlanningLocatie locatie = alsPlanningLocatie(afspraak.getLocatie());
        return !laadPlanning(List.of(locatie), dossier.getCeremonieSoort(), datum, datum, dossier)
                .isVrij(locatie, datum, tijd);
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
        } catch (TijdslotNietBeschikbaarException e) {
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
    private List<PlanningLocatie> alleLocaties(MarriageTypeEntity type) {
        List<PlanningLocatie> locaties = type.getLocation() != null
                ? List.of(alsPlanningLocatie(type.getLocation().getLocatie()))
                : planningRepository.findLocaties();
        if (type.getSoort() != CeremonieSoort.GROOT || locaties.stream().anyMatch(PlanningLocatie::vrijeLocatie)) {
            return locaties;
        }
        List<PlanningLocatie> metVrijeLocatie = new ArrayList<>(locaties);
        locatieRepository.findFirstByVrijeLocatieTrue()
                .map(AfspraakPlanningServiceImpl::alsPlanningLocatie)
                .ifPresent(metVrijeLocatie::add);
        return metVrijeLocatie;
    }

    private static PlanningLocatie alsPlanningLocatie(TrouwlocatieEntity locatie) {
        return new PlanningLocatie(locatie.getId(), locatie.isVrijeLocatie());
    }

    /**
     * De locaties waaruit het tijdslot van dit dossier komt: de gekozen locatie bij een grote ceremonie, anders alle
     * locaties van de ceremoniesoort.
     */
    private List<PlanningLocatie> teKiezenLocaties(HuwelijksDossierEntity dossier) {
        if (dossier.getCeremonieSoort() == CeremonieSoort.GROOT && dossier.getLocatie() != null) {
            return List.of(alsPlanningLocatie(dossier.getLocatie()));
        }
        return alleLocaties(dossier.getHuwelijkstype());
    }

    /**
     * Haalt in drie queries alles op wat nodig is om de vrije tijdsloten van {@code locaties} van {@code van} tot en
     * met {@code tot} te bepalen, in plaats van een paar queries per dag. De afspraak van {@code eigenDossier}
     * (indien niet {@code null}) telt niet als bezet: dat dossier mag zijn eigen tijdslot opnieuw kiezen.
     */
    private Planning laadPlanning(List<PlanningLocatie> locaties, CeremonieSoort ceremonieSoort,
                                  LocalDate van, LocalDate tot, HuwelijksDossierEntity eigenDossier) {
        if (locaties.isEmpty()) {
            return new Planning(locaties, Map.of(), Set.of(), Map.of());
        }
        List<Long> locatieIds = locaties.stream().map(PlanningLocatie::id).toList();

        Map<Long, List<PlanningBeschikbaarheid>> beschikbaarhedenPerLocatie = planningRepository
                .findBeschikbaarheden(locatieIds, ceremonieSoort, van, tot).stream()
                .collect(groupingBy(PlanningBeschikbaarheid::locatieId, toUnmodifiableList()));
        Set<LocatieDatum> nietBeschikbaar = Set.copyOf(
                planningRepository.findNietBeschikbareDagen(locatieIds, van, tot));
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
    private static Bedrag berekenLocatiePrijs(Planning planning, PlanningLocatie locatie, LocalDate datum,
                                               PlanningBeschikbaarheid beschikbaarheid) {
        if (!locatie.vrijeLocatie()) {
            return beschikbaarheid.prijs();
        }
        List<Bedrag> dagTarieven = planning.beschikbaarheden(locatie.id(), datum).stream()
                .map(PlanningBeschikbaarheid::prijs)
                .toList();
        return VrijeLocatieTarief.bepaal(datum, beschikbaarheid.prijs(), dagTarieven);
    }

    private static List<LocalTime> genereerSlots(PlanningBeschikbaarheid beschikbaarheid) {
        List<LocalTime> slots = new ArrayList<>();
        int startMinuten = beschikbaarheid.startTijd().getHour() * 60
                + beschikbaarheid.startTijd().getMinute();
        int eindMinuten = beschikbaarheid.eindTijd().getHour() * 60
                + beschikbaarheid.eindTijd().getMinute();
        int duur = beschikbaarheid.duurInMinuten();
        for (int current = startMinuten;
             current + duur <= eindMinuten
                     || (beschikbaarheid.eindTijd().equals(TOT_MIDDERNACHT) && current + duur == 24 * 60);
             current += duur) {
            slots.add(LocalTime.of((current / 60) % 24, current % 60));
        }
        return slots;
    }

    /**
     * Beschikbaarheden, niet-beschikbare dagen en bezette tijden van een aantal locaties in een periode, zoals
     * geladen door {@link #laadPlanning}.
     */
    private record Planning(List<PlanningLocatie> locaties,
                            Map<Long, List<PlanningBeschikbaarheid>> beschikbaarhedenPerLocatie,
                            Set<LocatieDatum> nietBeschikbaar,
                            Map<LocatieDatum, Set<LocalTime>> bezet) {

        Planning {
            locaties = List.copyOf(locaties);
            beschikbaarhedenPerLocatie = Map.copyOf(beschikbaarhedenPerLocatie);
            nietBeschikbaar = Set.copyOf(nietBeschikbaar);
            bezet = Map.copyOf(bezet);
        }

        /** De beschikbaarheden die op {@code datum} voor de locatie gelden, leeg op een niet-beschikbare dag. */
        List<PlanningBeschikbaarheid> beschikbaarheden(long locatieId, LocalDate datum) {
            if (nietBeschikbaar.contains(new LocatieDatum(locatieId, datum))) {
                return List.of();
            }
            return beschikbaarhedenPerLocatie.getOrDefault(locatieId, List.of()).stream()
                    .filter(b -> b.dagVanDeWeek() == datum.getDayOfWeek()
                            && !b.ingangsdatum().isAfter(datum)
                            && !b.einddatum().isBefore(datum))
                    .toList();
        }

        /**
         * De beschikbaarheid waarin een ceremonie om {@code tijd} kan beginnen. Bij een zaal moet {@code tijd} een
         * tijdslot zijn; bij de vrije locatie mag elke tijd binnen een tijdvak, want het paar kiest zelf de locatie.
         */
        Optional<PlanningBeschikbaarheid> beschikbaarheidOp(PlanningLocatie locatie, LocalDate datum,
                                                            LocalTime tijd) {
            return beschikbaarheden(locatie.id(), datum).stream()
                    .filter(b -> locatie.vrijeLocatie() ? valtBinnen(b, tijd) : genereerSlots(b).contains(tijd))
                    .findFirst();
        }

        boolean isVrij(PlanningLocatie locatie, LocalDate datum, LocalTime tijd) {
            return !bezetteTijden(locatie, datum).contains(tijd)
                    && beschikbaarheidOp(locatie, datum, tijd).isPresent();
        }

        /**
         * De tijden waarop de locatie al geboekt is. De vrije locatie is nooit bezet: elk paar trouwt op een eigen
         * locatie, en de gemeente beoordeelt of er een trouwambtenaar beschikbaar is.
         */
        Set<LocalTime> bezetteTijden(PlanningLocatie locatie, LocalDate datum) {
            if (locatie.vrijeLocatie()) {
                return Set.of();
            }
            return bezet.getOrDefault(new LocatieDatum(locatie.id(), datum), Set.of());
        }

        private static boolean valtBinnen(PlanningBeschikbaarheid beschikbaarheid, LocalTime tijd) {
            return !tijd.isBefore(beschikbaarheid.startTijd())
                    && (tijd.isBefore(beschikbaarheid.eindTijd())
                    || beschikbaarheid.eindTijd().equals(TOT_MIDDERNACHT));
        }

        /** De vrije starttijden op {@code datum}, over alle locaties samen. */
        Set<LocalTime> vrijeTijden(LocalDate datum) {
            Set<LocalTime> vrij = new TreeSet<>();
            for (PlanningLocatie locatie : locaties) {
                Set<LocalTime> bezetOpDatum = bezetteTijden(locatie, datum);
                for (PlanningBeschikbaarheid b : beschikbaarheden(locatie.id(), datum)) {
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
