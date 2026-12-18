package nl.rotterdam.verbonden.core.features.dossier_import.domain;

import java.io.Serializable;
import java.util.List;
import java.util.UUID;

/**
 * De uitkomst van één rij uit het importbestand.
 *
 * @param rij           het rijnummer zoals Excel het toont
 * @param dossiernummer het dossiernummer uit de rij; {@code null} als het ontbrak
 * @param dossierId     het dossier in Verbonden: het bestaande, of het nieuwe na een import; anders {@code null}
 * @param meldingen     bij {@link Uitkomst#FOUT} de fouten; bij {@link Uitkomst#BESTOND_AL} de kolommen die verschillen
 */
public record ImportRijResultaat(
        int rij,
        String dossiernummer,
        Uitkomst uitkomst,
        UUID dossierId,
        List<String> meldingen
) implements Serializable {

    public enum Uitkomst {
        /** Een nieuw dossier: te importeren na een controle, geïmporteerd na een import. */
        NIEUW,
        /** Een dossier met dit dossiernummer bestond al; de rij wordt niet verwerkt. */
        BESTOND_AL,
        /** De rij bevat fouten. */
        FOUT,
        /** De voorbeeldrij uit de template; die wordt overgeslagen. */
        VOORBEELDRIJ
    }
}
