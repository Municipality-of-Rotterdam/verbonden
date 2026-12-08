package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditZoekopdracht;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditZoekresultaat;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.HashKetenControle;

import java.util.List;

/**
 * Het auditlog raadplegen: alleen voor de rol {@link nl.rotterdam.verbonden.core.identity.Roles#AUDIT AUDIT}, ook
 * los van de schermen. Elke raadpleging komt zelf ook in het auditlog, zodat te controleren is wie het auditlog
 * heeft gebruikt.
 *
 * <p>Elke methode gooit {@link org.springframework.security.access.AccessDeniedException} als de ingelogde
 * gebruiker de rol AUDIT niet heeft.
 */
public interface AuditRaadplegingService {

    /** Het hoogste aantal regels dat {@link #zoek} teruggeeft. */
    int MAX_ZOEKRESULTATEN = 500;

    /** Het hoogste aantal dossiers dat {@link #zoekDossiers} teruggeeft. */
    int MAX_DOSSIERS = 20;

    /**
     * Zoekt dossiers op BSN, buitenlands persoonsnummer of gekozen achternaam van een partner, of op (een deel van)
     * het dossier-ID, zoals het dossieroverzicht in het beheer. Bedoeld voor een vraag als "wie heeft in ons dossier
     * gekeken?". Het zoeken komt in het auditlog, met de gevonden dossiers maar zonder de zoekterm.
     *
     * @return hoogstens {@link #MAX_DOSSIERS} dossiers, nieuwste eerst; leeg bij een lege zoekterm
     */
    List<AuditDossierDto> zoekDossiers(String zoekterm);

    /** De nieuwste regels die aan de zoekopdracht voldoen, hoogstens {@link #MAX_ZOEKRESULTATEN}. */
    AuditZoekresultaat zoek(AuditZoekopdracht zoekopdracht);

    /** Alle regels die aan de zoekopdracht voldoen, oudste eerst, als CSV (UTF-8, puntkomma gescheiden). */
    byte[] exporteer(AuditZoekopdracht zoekopdracht);

    /**
     * Rekent de hash-keten van het hele auditlog na. Een regel die buiten de applicatie om is gewijzigd of
     * verwijderd, breekt de keten. Wie ook de hashes van alle latere regels opnieuw berekent, valt alleen op door
     * een bij een eerdere controle genoteerde {@link HashKetenControle#laatsteHash()} op te geven.
     *
     * @param eerderGenoteerdeHash de laatste hash van een eerdere controle; {@code null} of leeg om dat over te slaan
     */
    HashKetenControle controleerHashKeten(String eerderGenoteerdeHash);
}
