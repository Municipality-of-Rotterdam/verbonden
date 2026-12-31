package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Status van een dossier, vanaf concept tot en met de afhandeling. Een burger kan alleen een concept wijzigen
 * en heeft hoogstens één actief dossier. Een geannuleerd dossier blijft bewaard, maar telt niet meer mee.
 */
public enum DossierStatus {
    CONCEPT("Concept", true, false, false),
    INGEDIEND("Ingediend", true, true, true),
    TOEGEWEZEN("Toegewezen", true, true, true),
    IN_BEHANDELING("In behandeling", true, true, true),
    WACHT_OP_AANVULLING("Wacht op aanvulling", true, true, true),
    WACHT_OP_BETALING("Wacht op betaling", true, true, true),
    WACHT_OP_CEREMONIE("Wacht op ceremonie", true, true, true),
    AKTE_PASSEREN("Akte passeren", true, true, true),
    AKTE_GEPASSEERD("Akte gepasseerd", true, false, true),
    GEANNULEERD("Geannuleerd", false, false, false);

    public static final Set<DossierStatus> ACTIEVE_STATUSSEN = Arrays.stream(values())
            .filter(DossierStatus::isActief)
            .collect(Collectors.toUnmodifiableSet());


    private static final Map<DossierStatus, Set<DossierStatus>> OVERGANGEN = Map.of(
            CONCEPT, Set.of(INGEDIEND, GEANNULEERD),
            INGEDIEND, Set.of(TOEGEWEZEN, GEANNULEERD),
            TOEGEWEZEN, Set.of(IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING,
                    WACHT_OP_CEREMONIE, AKTE_PASSEREN, AKTE_GEPASSEERD, GEANNULEERD),
            IN_BEHANDELING, Set.of(TOEGEWEZEN, WACHT_OP_AANVULLING, WACHT_OP_BETALING,
                    WACHT_OP_CEREMONIE, GEANNULEERD),
            WACHT_OP_AANVULLING, Set.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_BETALING,
                    WACHT_OP_CEREMONIE, GEANNULEERD),
            WACHT_OP_BETALING, Set.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_AANVULLING,
                    WACHT_OP_CEREMONIE, GEANNULEERD),
            WACHT_OP_CEREMONIE, Set.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_AANVULLING,
                    WACHT_OP_BETALING, AKTE_PASSEREN, GEANNULEERD),
            AKTE_PASSEREN, Set.of(TOEGEWEZEN, AKTE_GEPASSEERD),
            AKTE_GEPASSEERD, Set.of(),
            GEANNULEERD, Set.of());

    private final String label;
    private final boolean actief;
    private final boolean toewijsbaar;
    private final boolean betaalmutatieMogelijk;

    DossierStatus(String label, boolean actief, boolean toewijsbaar, boolean betaalmutatieMogelijk) {
        this.label = label;
        this.actief = actief;
        this.toewijsbaar = toewijsbaar;
        this.betaalmutatieMogelijk = betaalmutatieMogelijk;
    }

    public String getLabel() {
        return label;
    }

    public boolean isActief() {
        return actief;
    }

    public boolean kanToewijzen() {
        return toewijsbaar;
    }

    /** Of het paar in deze status losse betaalmutaties kan hebben, die het apart betaalt. */
    public boolean isBetaalmutatieMogelijk() {
        return betaalmutatieMogelijk;
    }

    /**
     * Of een medewerker een betaalmutatie kan toevoegen. Dat kan ook bij een concept: het paar betaalt die dan mee met
     * de aanvraag. Niet bij een geïmporteerd concept: dat geldt als betaald en kan zonder betaling worden ingediend.
     */
    public boolean isBetaalmutatieToevoegenMogelijk(AanmaakKanaal kanaal) {
        return betaalmutatieMogelijk || this == CONCEPT && kanaal != AanmaakKanaal.IMPORT;
    }

    /** Of een medewerker nog een ontbrekende partner aan het dossier kan toevoegen. */
    public boolean isPartnerToevoegenMogelijk() {
        return actief && this != AKTE_GEPASSEERD;
    }

    /** Toegestane overgangen; sommige vereisen een specifieke actie zoals indienen of toewijzen. */
    public Set<DossierStatus> volgendeStatussen() {
        return Objects.requireNonNull(OVERGANGEN.get(this), "Ontbrekende overgangsmatrix voor " + this);
    }

    public boolean kanOvergaanNaar(DossierStatus doel) {
        return doel != null && volgendeStatussen().contains(doel);
    }
}
