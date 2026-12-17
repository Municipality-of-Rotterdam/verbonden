package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.FormComponent;
import org.apache.wicket.markup.html.form.validation.AbstractFormValidator;

/**
 * Controleert dat het aantal bezoekers past bij de ceremoniesoort van het gekozen huwelijkstype.
 */
class AantalBezoekersValidator extends AbstractFormValidator {

    private final FormComponent<ListMarriageTypeDto> huwelijkstype;
    private final FormComponent<Integer> aantalBezoekers;

    AantalBezoekersValidator(FormComponent<ListMarriageTypeDto> huwelijkstype, FormComponent<Integer> aantalBezoekers) {
        this.huwelijkstype = huwelijkstype;
        this.aantalBezoekers = aantalBezoekers;
    }

    @Override
    public FormComponent<?>[] getDependentFormComponents() {
        ListMarriageTypeDto type = huwelijkstype.getModelObject();
        if (type == null || type.soort() == CeremonieSoort.KLEIN) {
            return new FormComponent<?>[]{huwelijkstype};
        }
        return new FormComponent<?>[]{huwelijkstype, aantalBezoekers};
    }

    @Override
    public void validate(Form<?> form) {
        valideer(aantalBezoekers, huwelijkstype.getConvertedInput(), aantalBezoekers.getConvertedInput());
    }

    /**
     * Ook los te gebruiken, zodra de gebruiker het veld verlaat: dan staat het gekozen huwelijkstype al in het model.
     */
    static void valideer(FormComponent<Integer> aantalBezoekers, ListMarriageTypeDto type, Integer aantal) {
        if (type == null || type.soort() == CeremonieSoort.KLEIN || aantal == null) {
            return;
        }
        CeremonieSoort soort = type.soort();
        if (aantal < soort.getMinAantalBezoekers() || aantal > soort.getMaxAantalBezoekers()) {
            aantalBezoekers.error("Bij een " + soort.getLabel().toLowerCase() + " huwelijk komen minimaal "
                    + soort.getMinAantalBezoekers() + " en maximaal "
                    + soort.getMaxAantalBezoekers() + " bezoekers.");
        }
    }
}
