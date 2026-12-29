package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

/**
 * Een onderdeel dat nog ingevuld moet worden voordat het dossier compleet is en ingediend kan worden.
 */
public enum OntbrekendOnderdeel {
    TAAL,
    DATUM,
    LOCATIE,
    PARTNER_GEKOPPELD,
    ACHTERNAMEN,
    /** Een medewerker moet de identiteit van een partner nog controleren. */
    IDENTITEIT,
    GETUIGEN,
    AANTAL_BEZOEKERS
}
