package nl.rotterdam.verbonden.core.features.marriage_type_administration.domain;

public class HuwelijkstypeInGebruikException extends RuntimeException {
    public HuwelijkstypeInGebruikException() {
        super("Dit huwelijkstype is gekoppeld aan een dossier. De ceremoniesoort kan niet worden gewijzigd en het huwelijkstype kan niet worden verwijderd. Zet het zo nodig op inactief.");
    }
}
