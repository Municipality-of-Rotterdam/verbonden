package nl.rotterdam.verbonden.core.features.dossier_audit.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.features.dossier_audit.application.AuditRaadplegingService;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.HashKetenControle;
import nl.rotterdam.verbonden.core.identity.Roles;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.spring.injection.annot.SpringBean;

/**
 * De hash-keten van het auditlog controleren. Toont de laatste hash, die de auditor bij elke controle buiten de
 * applicatie noteert; bij de volgende controle vult hij die in, zodat ook opvalt als iemand de hele keten opnieuw
 * heeft opgebouwd.
 */
@AuthorizeInstantiation(Roles.AUDIT)
public class HashKetenPage extends AdministrationBasePage {

    @SpringBean
    private AuditRaadplegingService auditRaadplegingService;

    private final Model<String> eerdereHash = Model.of("");

    /** {@code null} zolang er niet is gecontroleerd. */
    private HashKetenControle controle;

    public HashKetenPage() {
        WebMarkupContainer uitkomst = new WebMarkupContainer("uitkomst") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(controle != null);
            }
        };
        uitkomst.add(
                new Label("oordeel", LambdaModel.of(this::oordeel)),
                new Label("gecontroleerd", LambdaModel.of(() -> controle == null ? "" : controle.gecontroleerd())),
                new Label("zonderHash", LambdaModel.of(() -> controle == null ? "" : controle.zonderHash())),
                // Alleen na een goede controle: een hash van een gewijzigd log mag niet het nieuwe anker worden
                new WebMarkupContainer("hashOmTeNoteren") {
                    @Override
                    protected void onConfigure() {
                        super.onConfigure();
                        setVisible(controle != null && controle.klopt());
                    }
                }.add(new Label("laatsteHash", LambdaModel.of(() -> controle == null || controle.laatsteHash() == null
                        ? "-" : controle.laatsteHash()))),
                new WebMarkupContainer("nietNoteren") {
                    @Override
                    protected void onConfigure() {
                        super.onConfigure();
                        setVisible(controle != null && !controle.klopt());
                    }
                }
        );

        Form<Void> form = new Form<>("controleForm");
        form.add(
                new RdFormFieldTextInput<>("eerdereHash", eerdereHash, Model.of("Laatste hash van de vorige controle"),
                        Model.of("Laat leeg bij de eerste controle")),
                new RdButton("controleerButton", Model.of("Controleren")) {
                    @Override
                    public void onSubmit() {
                        controle = auditRaadplegingService.controleerHashKeten(eerdereHash.getObject());
                    }
                }
        );
        pageBody.add(new BookmarkablePageLink<>("terugLink", AuditAdministrationPage.class), form, uitkomst);
    }

    private String oordeel() {
        if (controle == null) {
            return "";
        }
        if (controle.eersteAfwijkingId() != null) {
            return "De keten klopt niet vanaf regel " + controle.eersteAfwijkingId()
                    + ". Die regel, of een regel ervoor, is buiten de applicatie om gewijzigd of verwijderd.";
        }
        if (Boolean.FALSE.equals(controle.eerdereHashGevonden())) {
            return "De keten klopt op zich, maar de hash van de vorige controle staat er niet in. Het auditlog is "
                    + "mogelijk opnieuw opgebouwd, of de hash is verkeerd overgenomen.";
        }
        if (Boolean.TRUE.equals(controle.eerdereHashGevonden())) {
            return "De keten klopt, en de hash van de vorige controle staat erin.";
        }
        return "De keten klopt.";
    }
}
