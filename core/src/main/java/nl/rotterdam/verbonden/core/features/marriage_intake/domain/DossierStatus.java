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
    CONCEPT("Concept", true, false),
    INGEDIEND("Ingediend", true, true),
    TOEGEWEZEN("Toegewezen", true, false),
    IN_BEHANDELING("In behandeling", true, true),
    WACHT_OP_AANVULLING("Wacht op aanvulling", true, true),
    WACHT_OP_BETALING("Wacht op betaling", true, true),
    WACHT_OP_CEREMONIE("Wacht op ceremonie", true, true),
    AKTE_PASSEREN("Akte passeren", true, false),
    AKTE_GEPASSEERD("Akte gepasseerd", true, false),
    GEANNULEERD("Geannuleerd", false, false);

    public static final Set<DossierStatus> ACTIEF = Arrays.stream(values())
            .filter(DossierStatus::isActief)
            .collect(Collectors.toUnmodifiableSet());
    /** Na het indienen kan een medewerker een betaalmutatie toevoegen en kan de burger die betalen. */
    public static final Set<DossierStatus> BETAALMUTATIES_MOGELIJK =
            Set.copyOf(EnumSet.complementOf(EnumSet.of(CONCEPT, GEANNULEERD)));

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
            AKTE_PASSEREN, Set.of(AKTE_GEPASSEERD),
            AKTE_GEPASSEERD, Set.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_AANVULLING,
                    WACHT_OP_BETALING, WACHT_OP_CEREMONIE, AKTE_PASSEREN, GEANNULEERD),
            GEANNULEERD, Set.of());

    private final String label;
    private final boolean actief;
    private final boolean toewijsbaar;

    DossierStatus(String label, boolean actief, boolean toewijsbaar) {
        this.label = label;
        this.actief = actief;
        this.toewijsbaar = toewijsbaar;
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

    /** Toegestane overgangen; sommige vereisen een specifieke actie zoals indienen of toewijzen. */
    public Set<DossierStatus> volgendeStatussen() {
        return Objects.requireNonNull(OVERGANGEN.get(this), "Ontbrekende overgangsmatrix voor " + this);
    }

    public boolean kanOvergaanNaar(DossierStatus doel) {
        return doel != null && volgendeStatussen().contains(doel);
    }
}
