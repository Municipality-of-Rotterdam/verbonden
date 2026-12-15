package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import java.time.LocalDate;

/**
 * Geeft dossiernummers uit voor nieuwe dossiers.
 */
public interface DossiernummerService {

    /**
     * Het volgende dossiernummer van de maand van {@code aanmaakdatum}: {@code vb-<jaar>-<maand>-<volgnummer>},
     * met de maand als Nederlandse afkorting van drie letters, bijvoorbeeld {@code vb-2027-mrt-12}. Het volgnummer
     * begint elke maand bij 1. Moet binnen de transactie draaien die het dossier opslaat.
     */
    String volgendDossiernummer(LocalDate aanmaakdatum);
}
