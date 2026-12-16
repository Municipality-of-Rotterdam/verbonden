package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.nl_design_system.wicket.components.form_field_textarea.RdFormFieldTextArea;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldFileUpload;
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
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.upload.FileUpload;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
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
        form.setOnderwerp("Informatie over uw voorgenomen "
                + dossier.registratieType().getLabel().toLowerCase(Locale.ROOT)
                + " (" + dossier.dossiernummer() + ")");
        form.setInhoud("""
                Met vriendelijke groet,

                Afdeling Burgerzaken
                Gemeente Rotterdam

                PS: U kunt niet direct antwoorden op deze e-mail. Stuur uw e-mail naar kcc2@rotterdam.nl.
                Zet in het onderwerp van uw e-mail uw dossiernummer.
                """.stripTrailing());
        pageBody.add(
                new Label("titel", "E-mail opstellen - dossier " + dossier.dossiernummer()),
                new BookmarkablePageLink<>("terugLink", DossierDetailPage.class, parametersVoor(dossierId, DossierTab.COMMUNICATIE)),
                new FeedbackPanel("feedback"),
                new Label("ontvangers", ontvangers.isEmpty() ? "-" : String.join(", ", ontvangers)),
                new Label("geenOntvangers", "Er is geen e-mailadres bekend voor de partners. Voeg eerst een e-mailadres toe.")
                        .setVisible(ontvangers.isEmpty()),
                new CreateDossierMailForm("mailForm", form, ontvangers)
        );
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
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
                    new RdFormFieldTextInput<>("onderwerp",
                            LambdaModel.of(getModel(), DossierMailFormDto::getOnderwerp, DossierMailFormDto::setOnderwerp),
                            Model.of("Onderwerp"))
                            .setRequired(true)
                            .withTextInput((input, field) -> input.add(StringValidator.maximumLength(255))),
                    new RdFormFieldTextArea<>("inhoud",
                            LambdaModel.of(getModel(), DossierMailFormDto::getInhoud, DossierMailFormDto::setInhoud),
                            Model.of("Bericht"))
                            .setRequired(true)
                            .withTextArea((input, field) -> {
                                input.add(StringValidator.maximumLength(100_000));
                                input.add(AttributeModifier.replace("rows", 12));
                            }),
                    new RdFormFieldFileUpload("bijlagen", uploads, Model.of("Bijlagen"))
                            .withInput(input -> input.add(
                                    AttributeModifier.replace("multiple", "multiple"),
                                    AttributeModifier.replace("accept", DossierBestandType.alleExtensies().stream()
                                            .map(extensie -> "." + extensie).collect(Collectors.joining(","))),
                                    AttributeModifier.replace("data-selected-files", "gekozenBijlagen"),
                                    AttributeModifier.replace("aria-describedby", "bijlagenHelp"))),
                    new Label("bestandstypen", String.join(", ", DossierBestandType.alleExtensies())),
                    new RdButton("versturen", Model.of("E-mail versturen")).setEnabled(!ontvangers.isEmpty())
            );
        }

        @Override
        protected void onSubmit() {
            if (ontvangers.isEmpty()) {
                error("Er is geen e-mailadres bekend voor de partners.");
                return;
            }
            List<FileUpload> bestanden = uploads.getObject() != null ? uploads.getObject() : List.of();
            if (bestanden.size() > 10 || bestanden.stream().mapToLong(FileUpload::getSize).sum() > DossierBestandType.MAX_GROOTTE) {
                error("Kies maximaal 10 bestanden van samen maximaal 20 MB.");
                return;
            }
            try {
                List<HandmatigeMailBijlageDto> bijlagen = bestanden.stream()
                        .map(b -> new HandmatigeMailBijlageDto(b.getClientFileName(), b.getContentType(), b.getBytes()))
                        .toList();
                dossierMailService.verstuurHandmatig(dossierId,
                        new CreateHandmatigeDossierMailDto(getModelObject().getOnderwerp(), getModelObject().getInhoud(),
                                bijlagen, ontvangers));
                getSession().info("De e-mail staat klaar voor verzending.");
                naarDetailPagina(DossierTab.COMMUNICATIE);
            } catch (IllegalArgumentException e) {
                error(e.getMessage());
            }
        }
    }
}
