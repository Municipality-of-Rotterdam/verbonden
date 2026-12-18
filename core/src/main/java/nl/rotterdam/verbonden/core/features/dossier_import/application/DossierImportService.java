package nl.rotterdam.verbonden.core.features.dossier_import.application;

import nl.rotterdam.verbonden.core.features.dossier_import.domain.DossierImportResultaat;

/**
 * Importeert dossiers uit een Excel-bestand, bijvoorbeeld bij de overstap van een ander systeem. Een dossier waarvan
 * het dossiernummer al bestaat, wordt niet gewijzigd. De voorbeeldrij uit de template wordt overgeslagen.
 */
public interface DossierImportService {

    /**
     * Een Excel-template met uitleg, een voorbeeldrij en keuzelijsten met de actuele waarden uit beheer.
     */
    byte[] maakTemplate();

    /**
     * Controleert het bestand zonder iets op te slaan.
     */
    DossierImportResultaat controleer(byte[] xlsx);

    /**
     * Slaat de nieuwe dossiers op, maar alleen als het hele bestand foutloos is; anders wordt niets opgeslagen.
     */
    DossierImportResultaat importeer(byte[] xlsx);
}
