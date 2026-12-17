package nl.rotterdam.verbonden.core.features.babs_administration.ui;

import nl.rotterdam.verbonden.core.domain.PersonFullName;
import org.apache.wicket.util.convert.ConversionException;
import org.apache.wicket.validation.IValidatable;
import org.apache.wicket.validation.IValidator;
import org.apache.wicket.validation.ValidationError;

import java.util.Locale;

/**
 * Controleert een naam in een tekstveld met een {@code String}-model volgens de regels van {@link PersonFullName},
 * met dezelfde meldingen als {@link PersonFullNameWicketConverter}.
 * <p>
 * Gebruik dit in plaats van de converter waar een eerder opgeslagen naam niet aan die regels hoeft te voldoen: het
 * veld toont dan de opgeslagen naam, zodat de medewerker hem kan verbeteren, en pas bij opslaan volgt de melding.
 */
public class PersonFullNameValidator implements IValidator<String> {

    private static final PersonFullNameWicketConverter CONVERTER = new PersonFullNameWicketConverter();

    @Override
    public void validate(IValidatable<String> validatable) {
        try {
            CONVERTER.convertToObject(validatable.getValue(), Locale.ROOT);
        } catch (ConversionException e) {
            ValidationError fout = new ValidationError(e.getMessage()).addKey(e.getResourceKey());
            if (e.getVariables() != null) {
                e.getVariables().forEach(fout::setVariable);
            }
            validatable.error(fout);
        }
    }
}
