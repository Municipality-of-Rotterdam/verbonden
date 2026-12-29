package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import java.util.UUID;

/**
 * Aan dit dossier ontbreekt geen tweede partner (meer), bijvoorbeeld omdat die zich intussen zelf heeft gekoppeld.
 */
public class PartnerToevoegenNietMogelijkException extends RuntimeException {

    public PartnerToevoegenNietMogelijkException(UUID dossierId, int aantalPartners) {
        super("Aan dossier " + dossierId + " met " + aantalPartners + " partner(s) kan geen partner 2 worden toegevoegd");
    }
}
