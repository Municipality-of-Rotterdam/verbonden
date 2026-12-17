package nl.rotterdam.verbonden.core.features.dossier_import.domain;

import java.io.Serializable;
import java.util.List;

/**
 * Wat een controle of import van een Excel-bestand met dossiers opleverde.
 *
 * @param bestandsfouten fouten in het bestand als geheel, zoals een ontbrekend tabblad of een ontbrekende verplichte
 *                       kolom; dan zijn er geen rijen gelezen
 * @param rijen          per gelezen rij de uitkomst, in de volgorde van het bestand
 * @param geimporteerd   of de nieuwe dossiers zijn opgeslagen; {@code false} na een controle, of als er fouten waren
 */
public record DossierImportResultaat(
        List<String> bestandsfouten,
        List<ImportRijResultaat> rijen,
        boolean geimporteerd
) implements Serializable {

    public boolean heeftFouten() {
        return !bestandsfouten.isEmpty() || aantal(ImportRijResultaat.Uitkomst.FOUT) > 0;
    }

    public long aantal(ImportRijResultaat.Uitkomst uitkomst) {
        return rijen.stream().filter(rij -> rij.uitkomst() == uitkomst).count();
    }
}
