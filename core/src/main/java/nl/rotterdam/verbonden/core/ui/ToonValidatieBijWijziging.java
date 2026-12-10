package nl.rotterdam.verbonden.core.ui;

import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import org.apache.wicket.Component;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.form.AjaxFormComponentUpdatingBehavior;

/**
 * Valideert een veld zodra de gebruiker het verlaat na een wijziging (bijv. met de tab-toets) en tekent het
 * opnieuw, zodat een validatiefout direct verschijnt en na verbetering weer verdwijnt.
 */
public final class ToonValidatieBijWijziging extends AjaxFormComponentUpdatingBehavior {

    private final Component[] teTekenen;

    public ToonValidatieBijWijziging(Component... teTekenen) {
        this("change", teTekenen);
    }

    private ToonValidatieBijWijziging(String event, Component... teTekenen) {
        super(event);
        this.teTekenen = teTekenen;
    }

    /**
     * Voor {@code RdFormFieldTextInput.withTextInput(ToonValidatieBijWijziging::opTekstveld)}.
     */
    public static void opTekstveld(Component textInput, RdFormFieldTextInput<?> veld) {
        textInput.add(new ToonValidatieBijWijziging(veld));
    }

    public static void bijVerlaten(Component textInput, RdFormFieldTextInput<?> veld) {
        textInput.add(new ToonValidatieBijWijziging("blur", veld));
    }

    @Override
    protected void onUpdate(AjaxRequestTarget target) {
        target.add(teTekenen);
    }

    @Override
    protected void onError(AjaxRequestTarget target, RuntimeException e) {
        target.add(teTekenen);
    }
}
