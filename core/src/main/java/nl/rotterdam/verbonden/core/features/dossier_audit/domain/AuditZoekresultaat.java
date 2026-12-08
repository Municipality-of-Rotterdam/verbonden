package nl.rotterdam.verbonden.core.features.dossier_audit.domain;

import java.io.Serializable;
import java.util.List;

/**
 * De nieuwste regels die aan een {@link AuditZoekopdracht} voldoen.
 *
 * @param regels de nieuwste regels, hoogstens het maximum dat de zoekfunctie toont
 * @param totaal het aantal regels dat aan de zoekopdracht voldoet; groter dan het aantal getoonde regels als er
 *               meer zijn
 */
public record AuditZoekresultaat(List<AuditRegelDto> regels, long totaal) implements Serializable {

    public AuditZoekresultaat {
        regels = List.copyOf(regels);
    }

    public boolean isOnvolledig() {
        return totaal > regels.size();
    }
}
