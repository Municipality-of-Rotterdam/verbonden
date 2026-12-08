package nl.rotterdam.verbonden.core.features.dossier_audit.domain;

import java.util.Locale;

/**
 * Wat een medewerker met een dossier, of met het auditlog zelf, heeft gedaan; vastgelegd in het auditlog. Voeg alleen waarden toe: bestaande
 * regels in het auditlog verwijzen naar deze namen.
 */
public enum AuditActie {

    /** De gegevens van het dossier, inclusief persoonsgegevens van de partners, bekeken. */
    DOSSIER_BEKEKEN,

    /** Alle gegevens van het dossier geëxporteerd (JSON). */
    DOSSIER_GEEXPORTEERD,

    /** Een aan het dossier toegevoegd bestand gedownload. */
    BESTAND_GEDOWNLOAD,

    /** De inhoud van een aan de partners verstuurde e-mail bekeken. */
    EMAIL_BEKEKEN,

    /** Het dossier staat in een geëxporteerde trouwlijst. */
    TROUWLIJST_GEEXPORTEERD,

    /** Het dossier aangemaakt, aan de balie of in een videogesprek. */
    DOSSIER_AANGEMAAKT,

    /** Soort ceremonie, huwelijkstype, locatie, taal of aantal bezoekers gewijzigd. */
    CEREMONIE_GEWIJZIGD,

    /** De door het paar gekozen vrije trouwlocatie goedgekeurd. */
    VRIJE_TROUWLOCATIE_GOEDGEKEURD,

    /** De datum of het tijdstip van het huwelijk gewijzigd. */
    AFSPRAAK_GEWIJZIGD,

    /** Contact- of persoonsgegevens van een partner gewijzigd. */
    PARTNER_GEWIJZIGD,

    /** Getuigen toegevoegd, gewijzigd of verwijderd. */
    GETUIGEN_GEWIJZIGD,

    /** Extra's (ringen, muziek, trouwboekje, internationale akte) gewijzigd. */
    EXTRAS_GEWIJZIGD,

    /** Het dossier ingediend. */
    DOSSIER_INGEDIEND,

    /** Het dossier geaccepteerd. */
    DOSSIER_GEACCEPTEERD,

    /** Het dossier afgewezen. */
    DOSSIER_AFGEWEZEN,

    /** Het dossier geannuleerd. */
    DOSSIER_GEANNULEERD,

    /** Een bestand aan het dossier toegevoegd. */
    BESTAND_TOEGEVOEGD,

    /** Een bestand van het dossier verwijderd. */
    BESTAND_VERWIJDERD,

    /** Een notitie aan het dossier toegevoegd. */
    NOTITIE_TOEGEVOEGD,

    /** Een betaalmutatie aan het dossier toegevoegd. */
    BETAALMUTATIE_TOEGEVOEGD,

    /** Een betaalmutatie van het dossier verwijderd. */
    BETAALMUTATIE_VERWIJDERD,

    /** Dossiers opgezocht om het auditlog ervan te bekijken (rol AUDIT). Hoort niet bij één dossier. */
    DOSSIERS_OPGEZOCHT_VOOR_AUDIT,

    /** Het auditlog doorzocht (rol AUDIT). Hoort niet bij één dossier. */
    AUDITLOG_DOORZOCHT,

    /** Regels uit het auditlog geëxporteerd (rol AUDIT). Hoort niet bij één dossier. */
    AUDITLOG_GEEXPORTEERD,

    /** De hash-keten van het auditlog gecontroleerd (rol AUDIT). Hoort niet bij één dossier. */
    HASHKETEN_GECONTROLEERD;

    /** De naam leesbaar, bijvoorbeeld "Dossier bekeken". */
    public String getLabel() {
        String tekst = name().replace('_', ' ').toLowerCase(Locale.ROOT)
                .replace("geexporteerd", "geëxporteerd");
        return Character.toUpperCase(tekst.charAt(0)) + tekst.substring(1);
    }
}
