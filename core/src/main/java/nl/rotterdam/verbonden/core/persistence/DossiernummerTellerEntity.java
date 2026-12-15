package nl.rotterdam.verbonden.core.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Het laatst uitgegeven volgnummer van een maand, voor de dossiernummers van die maand.
 */
@Entity
@Table(name = "dossiernummer_tellers")
public class DossiernummerTellerEntity {

    /**
     * Jaar en maand als {@code jjjj-mm}, bijvoorbeeld {@code 2027-01}.
     */
    @Id
    @Column(name = "jaar_maand", length = 7)
    private String jaarMaand;

    @Column(name = "laatste_volgnummer", nullable = false)
    private int laatsteVolgnummer;

    protected DossiernummerTellerEntity() {
    }

    /**
     * Geeft het volgende volgnummer van deze maand uit.
     */
    public int volgendVolgnummer() {
        return ++laatsteVolgnummer;
    }
}
