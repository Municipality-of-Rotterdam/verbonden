package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.nl_design_system.wicket.components.form_field_textarea.RdFormFieldTextArea;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldFileUpload;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.domain.EmailadresOngeldigException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandType;
import nl.rotterdam.verbonden.core.features.dossier_mail.application.DossierMailService;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.CreateHandmatigeDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.HandmatigeMailBijlageDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.head.JavaScriptHeaderItem;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.upload.FileUpload;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.model.StringResourceModel;
import org.apache.wicket.model.util.ListModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.util.lang.Bytes;
import org.apache.wicket.validation.validator.StringValidator;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

@AuthorizeInstantiation({Roles.MEDEWERKER, Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER})
public class DossierMailCreatePage extends DossierBeheerBasePage {

    @SpringBean
    private DossierMailService dossierMailService;

    public DossierMailCreatePage(PageParameters params) {
        super(params);
        List<PartnerGegevensDto> partners = dossier.partners().stream().map(p -> p.gegevens()).toList();
        List<String> ontvangers = partners.stream().map(PartnerGegevensDto::emailadres)
                .filter(Objects::nonNull).map(email -> email.getValue()).distinct().toList();
        DossierMailFormDto form = new DossierMailFormDto();
        form.setOntvangers(String.join(", ", ontvangers));
        form.setOnderwerp(new StringResourceModel("mail.opstellen.onderwerp", this)
                .setParameters(dossier.registratieType().getLabel().toLowerCase(Locale.ROOT), dossier.dossiernummer())
                .getObject());
        form.setInhoud(getString("mail.opstellen.inhoud.standaard"));
        pageBody.add(
                new Label("titel", new StringResourceModel("mail.opstellen.titel", this)
                        .setParameters(dossier.dossiernummer())),
                new BookmarkablePageLink<>("terugLink", DossierDetailPage.class,
                        parametersVoor(dossierId, DossierTab.COMMUNICATIE))
                        .add(new Label("terugLabel", new ResourceModel("mail.opstellen.terug"))),
                new FeedbackPanel("feedback"),
                new Label("geenOntvangers", new ResourceModel("mail.opstellen.geen.ontvangers"))
                        .setVisible(ontvangers.isEmpty()),
                new CreateDossierMailForm("mailForm", form, ontvangers)
        );
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(CssHeaderItem.forReference(
                new PackageResourceReference(DossierMailCreatePage.class, "DossierMailCreatePage.css")));
        response.render(JavaScriptHeaderItem.forReference(
                new PackageResourceReference(DossierMailCreatePage.class, "dossier-mail-upload.js")));
    }

    private class CreateDossierMailForm extends Form<DossierMailFormDto> {
        private final ListModel<FileUpload> uploads = new ListModel<>();
        private final List<String> ontvangers;

        CreateDossierMailForm(String id, DossierMailFormDto form, List<String> ontvangers) {
            super(id, Model.of(form));
            this.ontvangers = List.copyOf(ontvangers);
            setMultiPart(true);
            setMaxSize(Bytes.bytes(DossierBestandType.MAX_GROOTTE + 1024 * 1024));
            setFileMaxSize(Bytes.bytes(DossierBestandType.MAX_GROOTTE));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(
                    new RdFormFieldTextInput<>("ontvangers",
                            LambdaModel.of(getModel(), DossierMailFormDto::getOntvangers, DossierMailFormDto::setOntvangers),
                            new ResourceModel("mail.opstellen.ontvangers.label"),
                            new ResourceModel("mail.opstellen.ontvangers.help"))
                            .add(AttributeModifier.append("class", "w-100"))
                            .setRequired(true)
                            .withTextInput((input, field) -> input.add(
                                    AttributeModifier.append("class", "w-100"),
                                    AttributeModifier.replace("maxlength", 2600),
                                    StringValidator.maximumLength(2600))),
                    new RdFormFieldTextInput<>("onderwerp",
                            LambdaModel.of(getModel(), DossierMailFormDto::getOnderwerp, DossierMailFormDto::setOnderwerp),
                            new ResourceModel("mail.opstellen.onderwerp.label"))
                            .add(AttributeModifier.append("class", "w-100"))
                            .setRequired(true)
                            .withTextInput((input, field) -> input.add(
                                    AttributeModifier.append("class", "w-100"),
                                    StringValidator.maximumLength(255))),
                    new RdFormFieldTextArea<>("inhoud",
                            LambdaModel.of(getModel(), DossierMailFormDto::getInhoud, DossierMailFormDto::setInhoud),
                            new ResourceModel("mail.opstellen.bericht.label"))
                            .add(AttributeModifier.append("class", "w-100"))
                            .setRequired(true)
                            .withTextArea((input, field) -> {
                                input.add(StringValidator.maximumLength(100_000));
                                input.add(AttributeModifier.append("class", "w-100"));
                                input.add(AttributeModifier.replace("rows", 12));
                            }),
                    new RdFormFieldFileUpload("bijlagen", uploads, new ResourceModel("mail.opstellen.bijlagen.label"))
                            .withInput(input -> input.add(
                                    AttributeModifier.replace("multiple", "multiple"),
                                    AttributeModifier.replace("accept", DossierBestandType.alleExtensies().stream()
                                            .map(extensie -> "." + extensie).collect(Collectors.joining(","))),
                                    AttributeModifier.replace("data-selected-files", "gekozenBijlagen"),
                                    AttributeModifier.replace("aria-describedby", "bijlagenHelp"))),
                    new Label("bijlagenHelp", new StringResourceModel("mail.opstellen.bijlagen.help",
                            DossierMailCreatePage.this).setParameters(String.join(", ", DossierBestandType.alleExtensies()))),
                    new Label("geenBijlagen", new ResourceModel("mail.opstellen.bijlagen.geen"))
                            .add(AttributeModifier.replace("data-empty-label",
                                            new ResourceModel("mail.opstellen.bijlagen.geen")))
                            .add(AttributeModifier.replace("data-remove-label",
                                            new ResourceModel("mail.opstellen.bijlagen.verwijderen")))
                            .add(AttributeModifier.replace("data-remove-aria-label",
                                            new ResourceModel("mail.opstellen.bijlagen.verwijderen.aria")))
                            .add(AttributeModifier.replace("data-byte-unit",
                                            new ResourceModel("mail.opstellen.bijlagen.eenheid.bytes")))
                            .add(AttributeModifier.replace("data-kilobyte-unit",
                                            new ResourceModel("mail.opstellen.bijlagen.eenheid.kb")))
                            .add(AttributeModifier.replace("data-megabyte-unit",
                                            new ResourceModel("mail.opstellen.bijlagen.eenheid.mb")))
                            .add(AttributeModifier.replace("data-gigabyte-unit",
                                            new ResourceModel("mail.opstellen.bijlagen.eenheid.gb"))),
                    new RdButton("versturen", new ResourceModel("mail.opstellen.versturen"))
                            .setEnabled(!ontvangers.isEmpty())
            );
        }

        @Override
        protected void onSubmit() {
            if (ontvangers.isEmpty()) {
                error(getString("mail.opstellen.geen.ontvangers"));
                return;
            }
            List<FileUpload> bestanden = uploads.getObject() != null ? uploads.getObject() : List.of();
            if (bestanden.size() > 10 || bestanden.stream().mapToLong(FileUpload::getSize).sum() > DossierBestandType.MAX_GROOTTE) {
                error(new StringResourceModel("mail.opstellen.bijlagen.maximum", DossierMailCreatePage.this)
                        .setParameters(10, DossierBestandType.MAX_GROOTTE / (1024 * 1024)).getObject());
                return;
            }
            try {
                List<String> ontvangers = List.of(getModelObject().getOntvangers().split(",", -1)).stream()
                        .map(String::strip)
                        .map(adres -> {
                            try {
                                return new Emailadres(adres).getValue();
                            } catch (EmailadresOngeldigException e) {
                                throw new IllegalArgumentException(getString("mail.opstellen.ontvangers.ongeldig"));
                            }
                        })
                        .distinct()
                        .toList();
                List<HandmatigeMailBijlageDto> bijlagen = bestanden.stream()
                        .map(b -> new HandmatigeMailBijlageDto(b.getClientFileName(), b.getContentType(), b.getBytes()))
                        .toList();
                dossierMailService.verstuurHandmatig(dossierId,
                        new CreateHandmatigeDossierMailDto(getModelObject().getOnderwerp(), getModelObject().getInhoud(),
                                bijlagen, ontvangers, this.ontvangers));
                getSession().info(getString("mail.opstellen.verzonden"));
                naarDetailPagina(DossierTab.COMMUNICATIE);
            } catch (IllegalArgumentException e) {
                error(e.getMessage());
            }
        }
    }
}
