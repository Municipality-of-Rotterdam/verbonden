package nl.rotterdam.verbonden.core.domain;

import java.io.Serializable;

import static java.util.Objects.requireNonNull;

/**
 * Value type voor de opmerking die een medewerker bij een bijlage van een dossier zet. Spaties aan het begin en
 * einde worden verwijderd. Een opmerking is nooit leeg: geen opmerking is {@code null}.
 */
public record BijlageOpmerking(String value) implements ValueHolder<String>, Serializable {

    public static final int MAX_LENGTE = 255;

    public BijlageOpmerking {
        requireNonNull(value, "Opmerking mag niet null zijn");
        value = value.strip();

        if (value.isEmpty()) {
            throw new BijlageOpmerkingOngeldigException("Opmerking mag niet leeg zijn");
        }
        if (value.length() > MAX_LENGTE) {
            throw new BijlageOpmerkingOngeldigException(
                    "Opmerking is te lang: " + value.length() + " tekens (maximaal " + MAX_LENGTE + ")");
        }
    }

    @Override
    public String getValue() {
        return value;
    }
}
