package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButtonAppearance;
import nl.rotterdam.nl_design_system.wicket.components.form_field_checkbox.RdFormFieldCheckbox;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerHeeftAlDossierException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerNietInBrpException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerToevoegenNietMogelijkException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietWijzigbaarException;
import nl.rotterdam.verbonden.core.ui.ToonValidatieBijWijziging;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.form.AjaxFormComponentUpdatingBehavior;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.model.StringResourceModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.wicketstuff.minis.behavior.VisibleModelBehavior;

/**
 * Voegt partner 2 toe aan een dossier met één partner. De identiteitscontrole mag later, maar is nodig voordat het
 * dossier kan worden ingediend.
 */
public class DossierPartnerCreatePage extends DossierBeheerBasePage {

    public DossierPartnerCreatePage(PageParameters params) {
        super(params);
        if (!kanPartnerToevoegen(dossier)) {
            throw new RestartResponseException(DossierDetailPage.class,
                    parametersVoor(dossierId, DossierTab.PARTNERS));
        }
        pageBody.add(
                new Label("titel", new StringResourceModel("dossier.partner.toevoegen.titel", this)
                        .setParameters(dossier.dossiernummer())),
                new BookmarkablePageLink<>("terugLink", DossierDetailPage.class,
                        parametersVoor(dossierId, DossierTab.PARTNERS)),
                new FeedbackPanel("feedback"),
                new CreatePartnerForm("partnerForm")
        );
    }

    static boolean kanPartnerToevoegen(DossierDetailDto dossier) {
        return dossier.partners().size() == 1 && dossier.status().isPartnerToevoegenMogelijk();
    }

    private class CreatePartnerForm extends Form<CreatePartnerFormDto> {

        CreatePartnerForm(String id) {
            super(id, Model.of(new CreatePartnerFormDto()));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            IModel<CreatePartnerFormDto> model = getModel();

            WebMarkupContainer identificatie = new WebMarkupContainer("identificatie");
            identificatie.setOutputMarkupId(true);

            RdFormFieldCheckbox zonderBsn = new RdFormFieldCheckbox("zonderBsn",
                    LambdaModel.of(model, CreatePartnerFormDto::isZonderBsn, CreatePartnerFormDto::setZonderBsn),
                    new ResourceModel("dossier.partner.toevoegen.zonder.bsn"),
                    new ResourceModel("dossier.partner.toevoegen.zonder.bsn.uitleg"));
            zonderBsn.getControl().add(new AjaxFormComponentUpdatingBehavior("change") {
                @Override
                protected void onUpdate(AjaxRequestTarget target) {
                    target.add(identificatie);
                }
            });
            identificatie.add(
                    zonderBsn,
                    new RdFormFieldTextInput<>("bsn",
                            LambdaModel.of(model, CreatePartnerFormDto::getBsn, CreatePartnerFormDto::setBsn),
                            new ResourceModel("dossier.partner.toevoegen.bsn"))
                            .setModelType(BurgerServiceNummer.class)
                            .setRequired(true)
                            .withTextInput(ToonValidatieBijWijziging::bijVerlaten)
                            .add(new VisibleModelBehavior(model.map(f -> !f.isZonderBsn()))),
                    new PersoonsgegevensPanel("persoonsgegevens", model.map(CreatePartnerFormDto::getPersoonsgegevens))
                            .add(new VisibleModelBehavior(model.map(CreatePartnerFormDto::isZonderBsn)))
            );

            RdButton toevoegen = new RdButton("toevoegen", new ResourceModel("dossier.partner.toevoegen"));
            toevoegen.setAppearance(RdButtonAppearance.PRIMARY_ACTION);

            add(
                    identificatie,
                    new RdFormFieldTextInput<>("telefoonnummer",
                            LambdaModel.of(model, CreatePartnerFormDto::getTelefoonnummer,
                                    CreatePartnerFormDto::setTelefoonnummer),
                            new ResourceModel("dossier.partner.toevoegen.telefoonnummer"))
                            .setModelType(Telefoonnummer.class),
                    new RdFormFieldTextInput<>("emailadres",
                            LambdaModel.of(model, CreatePartnerFormDto::getEmailadres,
                                    CreatePartnerFormDto::setEmailadres),
                            new ResourceModel("dossier.partner.toevoegen.emailadres"))
                            .setModelType(Emailadres.class),
                    new RdFormFieldCheckbox("identiteitGecontroleerd",
                            LambdaModel.of(model, CreatePartnerFormDto::isIdentiteitGecontroleerd,
                                    CreatePartnerFormDto::setIdentiteitGecontroleerd),
                            new ResourceModel("dossier.partner.identiteit.gecontroleerd"),
                            new ResourceModel("dossier.partner.identiteit.gecontroleerd.uitleg")),
                    toevoegen
            );
        }

        @Override
        protected void onSubmit() {
            CreatePartnerFormDto f = getModelObject();
            if (!f.isZonderBsn() && f.getBsn().equals(dossier.partners().getFirst().gegevens().bsn())) {
                error(getString("dossier.partner.toevoegen.zelfde.bsn"));
                return;
            }
            try {
                dossierAdministrationService.createPartner(dossierId, f.naarDto());
                naarDetailPagina(DossierTab.PARTNERS);
            } catch (PartnerNietInBrpException | PartnerHeeftAlDossierException e) {
                error(e.getMessage());
            } catch (PartnerToevoegenNietMogelijkException | DossierNietWijzigbaarException e) {
                error(getString("dossier.partner.toevoegen.niet.mogelijk"));
            }
        }
    }
}
