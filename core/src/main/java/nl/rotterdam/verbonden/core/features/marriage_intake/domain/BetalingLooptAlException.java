package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import java.util.UUID;

/**
 * Er loopt al een betaling waarvan de bank de uitslag nog niet heeft gemeld. Een tweede betaling starten zou
 * dubbel betalen kunnen opleveren, en wie het dossier nu wijzigt, dient iets anders in dan er betaald wordt; laat de
 * burger wachten op de uitslag.
 */
public class BetalingLooptAlException extends RuntimeException {

    private final UUID dossierId;

    public BetalingLooptAlException(UUID dossierId, String message) {
        super(message);
        this.dossierId = dossierId;
    }

    /** Het dossier waarvoor de betaling loopt, zodat de burger naar de wachtpagina van dat dossier kan. */
    public UUID getDossierId() {
        return dossierId;
    }
}
