package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import java.util.Locale;

/**
 * De behandelaar van een dossier is de gebruikers-ID van een medewerker. Verbonden legt hem vast zonder spaties
 * eromheen en in kleine letters, zodat een verschil in schrijfwijze niet tot een andere behandelaar leidt.
 */
public final class Behandelaar {

    private Behandelaar() {
    }

    public static String normaliseer(String behandelaar) {
        return behandelaar == null ? null : behandelaar.strip().toLowerCase(Locale.ROOT);
    }

    /** Of de gebruiker met deze ID de behandelaar is; {@code false} als er geen behandelaar is. */
    public static boolean is(String gebruikerId, String behandelaar) {
        return behandelaar != null && gebruikerId != null && normaliseer(gebruikerId).equals(normaliseer(behandelaar));
    }
}
