package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;
import nl.rotterdam.verbonden.core.domain.BijlageOpmerkingOngeldigException;
import org.apache.wicket.util.convert.ConversionException;
import org.apache.wicket.util.convert.IConverter;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

public class BijlageOpmerkingWicketConverter implements IConverter<BijlageOpmerking> {

    @Override
    public @Nullable BijlageOpmerking convertToObject(String value, Locale locale) throws ConversionException {
        if (value.isBlank()) {
            return null;
        }
        try {
            return new BijlageOpmerking(value);
        } catch (BijlageOpmerkingOngeldigException e) {
            throw new ConversionException("Opmerking is te lang")
                    .setResourceKey("BijlageOpmerkingValidator")
                    .setVariable("max", BijlageOpmerking.MAX_LENGTE)
                    .setLocale(locale);
        }
    }

    @Override
    public String convertToString(BijlageOpmerking value, Locale locale) {
        return value.getValue();
    }
}
