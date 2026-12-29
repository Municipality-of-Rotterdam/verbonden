package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.OntbrekendOnderdeel;
import org.apache.wicket.Page;

import java.util.Arrays;

public enum IntakeStep {
    MIJN_DAG(MarriageIntakePage.class),
    DE_DAG(DeDagPage.class),
    JULLIE_GEGEVENS(JullieGegevensPage.class),
    DE_GETUIGEN(DeGetuigenPage.class),
    EXTRAS(ExtrasPage.class),
    CONTROLEREN(ControlerenPage.class);

    private final Class<? extends Page> pageClass;

    IntakeStep(Class<? extends Page> pageClass) {
        this.pageClass = pageClass;
    }

    public Class<? extends Page> pageClass() {
        return pageClass;
    }

    /**
     * Of deze stap in de voortgangslijst als afgerond telt. De stap Extra's telt pas als afgerond als de burger hem
     * heeft doorlopen, ook als er niets ontbreekt.
     */
    public boolean isAfgerond(DossierSamenvattingDto d) {
        return switch (this) {
            case MIJN_DAG -> d.registratieType() != null && d.ceremonieSoort() != null
                    && !d.ontbrekendeOnderdelen().contains(OntbrekendOnderdeel.TAAL);
            case DE_DAG -> !d.ontbrekendeOnderdelen().contains(OntbrekendOnderdeel.DATUM)
                    && !d.ontbrekendeOnderdelen().contains(OntbrekendOnderdeel.LOCATIE);
            case JULLIE_GEGEVENS -> !d.ontbrekendeOnderdelen().contains(OntbrekendOnderdeel.PARTNER_GEKOPPELD)
                    && !d.ontbrekendeOnderdelen().contains(OntbrekendOnderdeel.ACHTERNAMEN);
            case DE_GETUIGEN -> !d.ontbrekendeOnderdelen().contains(OntbrekendOnderdeel.GETUIGEN);
            case EXTRAS -> d.status() != DossierStatus.CONCEPT
                    || d.extrasDoorlopen() && !d.ontbrekendeOnderdelen().contains(OntbrekendOnderdeel.AANTAL_BEZOEKERS);
            case CONTROLEREN -> d.compleet();
        };
    }

    /**
     * De eerste stap die in de voortgangslijst nog niet is afgerond, of {@link #CONTROLEREN} als alles is ingevuld.
     */
    public static IntakeStep eersteOpenStap(DossierSamenvattingDto d) {
        return Arrays.stream(values())
                .filter(step -> !step.isAfgerond(d))
                .findFirst()
                .orElse(CONTROLEREN);
    }

    public static Class<? extends Page> pageVoor(OntbrekendOnderdeel onderdeel) {
        return switch (onderdeel) {
            case TAAL -> MIJN_DAG.pageClass;
            case DATUM -> DatumKiezenPage.class;
            case LOCATIE -> LocatieKiezenPage.class;
            case PARTNER_GEKOPPELD, ACHTERNAMEN, IDENTITEIT -> JULLIE_GEGEVENS.pageClass;
            case GETUIGEN -> DE_GETUIGEN.pageClass;
            case AANTAL_BEZOEKERS -> EXTRAS.pageClass;
        };
    }
}
