package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.config.MailConfig;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.InzageActie;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierInzageRepository;
import nl.rotterdam.verbonden.core.features.dossier_mail.application.DossierMailService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.OpvangendeMailSender;
import org.apache.wicket.Page;
import org.apache.wicket.ajax.AbstractAjaxTimerBehavior;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.apache.wicket.util.tester.FormTester;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossierMailPaginaTest extends BaseWicketTest {

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private DossierInzageRepository dossierInzageRepository;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private MailConfig mailConfig;

    @Autowired
    private DossierMailService dossierMailService;

    @Autowired
    private OpvangendeMailSender mailSender;

    /** De Spring-context, en dus de mailserver, is gedeeld: een storing uit een andere testklasse mag hier niet doorwerken. */
    @BeforeEach
    void resetMailserver() {
        mailSender.reset();
    }

    @Test
    void detailPagina_toontDeVerzondenMailsMetLinkNaarDeInhoud() {
        UUID dossierId = maakIngediendDossier();

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.COMMUNICATIE));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString())
                .contains("E-mails")
                .contains("Wij hebben uw aanvraag ontvangen")
                .contains("partner1@example.com", "partner2@example.com")
                .contains("In wacht")
                .contains("/mails/");
    }

    @Test
    void detailPagina_zonderMails_toontDatErNogGeenZijn() {
        UUID dossierId = testData.maakConceptDossier();

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.COMMUNICATIE));

        assertThat(tester.getLastResponseAsString()).contains("Er zijn nog geen e-mails verstuurd.");
        tester.assertVisible(pad("mailOpstellen"));
    }

    @Test
    void mailOpstellen_zonderOntvangers_toontMeldingEnSchakeltVersturenUit() {
        UUID dossierId = testData.maakConceptDossier();

        tester.startPage(DossierMailCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        assertThat(tester.getLastResponseAsString()).contains("Er is geen e-mailadres bekend voor de partners");
        tester.assertDisabled(pad("versturen"));
        assertPaginaSerialiseerbaar();
    }

    @Test
    void mailOpstellen_verstuurtAanPartnersEnToontMedewerkerInMaildetail() {
        UUID dossierId = maakIngediendDossier();
        tester.startPage(DossierMailCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        String dossiernummer = dossierAdministrationService.findDetail(dossierId).dossiernummer();
        assertThat(tester.getLastResponseAsString())
                .contains("partner1@example.com, partner2@example.com")
                .contains("value=\"Informatie over uw voorgenomen huwelijk (" + dossiernummer + ")\"")
                .contains("Met vriendelijke groet,", mailConfig.getOndertekening())
                .doesNotContain("PS: U kunt niet direct antwoorden")
                .contains("multiple=\"multiple\"");
        assertThat(tester.getLastResponseAsString())
                .contains("dossier-mail-upload-ver-", "data-selected-files=\"gekozenBijlagen\"",
                        "aria-live=\"polite\"", "Nog geen bestanden gekozen.",
                        "data-remove-label=\"Verwijderen\"", "data-remove-aria-label=\"Verwijder {0}\"",
                        "U kunt maximaal 10 bestanden kiezen. Samen mogen ze niet groter zijn dan 15 MB.",
                        "Onderwerp", "Bericht", "Bijlagen", "Terug naar dossier");
        assertThat(tester.getLastResponseAsString())
                .contains("dossier-mail-create-form", "DossierMailCreatePage-ver-",
                        "Alleen de partners ontvangen deze e-mail.");
        var document = Jsoup.parse(tester.getLastResponseAsString());
        assertThat(document.select("input[value*='partner1@example.com']")).isEmpty();
        List<Element> velden = List.of(
                document.selectFirst("input[value='Informatie over uw voorgenomen huwelijk (" + dossiernummer + ")']"),
                document.selectFirst("textarea"));
        assertThat(velden).allSatisfy(veld ->
                assertThat(veld.parents()).anyMatch(ouder -> ouder.hasClass("w-100")));
        assertPaginaSerialiseerbaar();

        FormTester form = formTester("mailForm");
        form.setValue(veld("mailForm", "onderwerp"), "Eigen onderwerp");
        form.setValue(veld("mailForm", "inhoud"), "Beste partners,\nEen bericht.");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("mailForm", "versturen"));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).contains("Eigen onderwerp", "partner1@example.com",
                "partner2@example.com", "De e-mail staat klaar voor verzending.");
        ListDossierMailDto mail = dossierAdministrationService.findMails(dossierId).stream()
                .filter(m -> m.onderwerp().equals("Eigen onderwerp")).findFirst().orElseThrow();
        tester.startPage(DossierMailDetailPage.class, DossierMailDetailPage.parametersVoor(dossierId, mail.id()));
        assertThat(tester.getLastResponseAsString()).contains("Opgesteld door", "medewerker", "Een bericht.");
    }

    @Test
    void mailOpstellen_metAntwoordadres_noemtDatAdresInDeStandaardtekst() {
        UUID dossierId = maakIngediendDossier();
        mailConfig.setAntwoordAdres("antwoord@example.org");
        try {
            tester.startPage(DossierMailCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        } finally {
            mailConfig.setAntwoordAdres(null);
        }

        assertThat(tester.getLastResponseAsString()).contains(
                "PS: U kunt niet direct antwoorden op deze e-mail. Stuur uw e-mail naar antwoord@example.org.",
                "Zet in het onderwerp van uw e-mail uw dossiernummer.");
    }

    @Test
    void mailOpstellen_verstuurtAlleenAanDePartners() {
        UUID dossierId = maakIngediendDossier();
        tester.startPage(DossierMailCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        FormTester form = formTester("mailForm");
        form.setValue(veld("mailForm", "onderwerp"), "Aan de partners");
        form.setValue(veld("mailForm", "inhoud"), "Bericht.");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("mailForm", "versturen"));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(dossierAdministrationService.findMails(dossierId))
                .filteredOn(mail -> mail.onderwerp().equals("Aan de partners"))
                .extracting(ListDossierMailDto::ontvanger)
                .containsExactlyInAnyOrder("partner1@example.com", "partner2@example.com");
    }

    @Test
    void mailOpstellen_vereistEenBericht() {
        UUID dossierId = maakIngediendDossier();
        tester.startPage(DossierMailCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        FormTester form = formTester("mailForm");
        form.setValue(veld("mailForm", "onderwerp"), "Onderwerp");
        form.setValue(veld("mailForm", "inhoud"), "");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("mailForm", "versturen"));

        tester.assertRenderedPage(DossierMailCreatePage.class);
        assertThat(tester.getLastResponseAsString()).contains("Bericht");
        assertThat(dossierAdministrationService.findMails(dossierId)).noneMatch(m -> m.onderwerp().equals("Onderwerp"));
    }

    @Test
    void mailOpstellen_metBijlage() throws IOException {
        UUID dossierId = maakIngediendDossier();
        Path bestand = Path.of("target", "mail-ui-bijlage.pdf");
        Files.writeString(bestand, "%PDF-1.7 voorbeeld");
        try {
            tester.startPage(DossierMailCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
            FormTester form = formTester("mailForm");
            form.setValue(veld("mailForm", "onderwerp"), "Met bijlage");
            form.setValue(veld("mailForm", "inhoud"), "Zie bijlage.");
            form.setFile(veld("mailForm", "bijlagen"), new org.apache.wicket.util.file.File(bestand.toFile()), "application/pdf");
            tester.addRequestHeader("sec-fetch-site", "same-origin");
            form.submit(veld("mailForm", "versturen"));

            tester.assertRenderedPage(DossierDetailPage.class);
            assertThat(dossierAdministrationService.findMails(dossierId))
                    .filteredOn(m -> m.onderwerp().equals("Met bijlage")).hasSize(2);
        } finally {
            Files.deleteIfExists(bestand);
        }
    }

    @Test
    void mailOpstellen_weigertGewijzigdeOntvangers() {
        UUID dossierId = testData.maakConceptDossier();
        long eersteVersie = marriageIntakeService.findPartnerGegevens(dossierId).getFirst().versie();
        marriageIntakeService.slaContactGegevensOp(dossierId, 1, eersteVersie, null,
                new Emailadres("partner1@example.com"));
        tester.startPage(DossierMailCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        long versie = marriageIntakeService.findPartnerGegevens(dossierId).stream()
                .filter(p -> p.volgorde() == 1).findFirst().orElseThrow().versie();
        marriageIntakeService.slaContactGegevensOp(dossierId, 1, versie, null, new Emailadres("nieuw@example.com"));
        FormTester form = formTester("mailForm");
        form.setValue(veld("mailForm", "onderwerp"), "Vertrouwelijk");
        form.setValue(veld("mailForm", "inhoud"), "Bericht");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("mailForm", "versturen"));

        tester.assertRenderedPage(DossierMailCreatePage.class);
        assertThat(dossierAdministrationService.findMails(dossierId))
                .noneMatch(m -> m.onderwerp().equals("Vertrouwelijk"));
        tester.assertErrorMessages("De e-mailadressen zijn gewijzigd. Open het formulier opnieuw en controleer de ontvangers.");
    }

    @Test
    @WithMockUser(username = "planner", roles = Roles.PLANNER)
    void planner_zietGeenLinkOmMailOpTeStellen() {
        UUID dossierId = testData.maakConceptDossier();
        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.COMMUNICATIE));

        tester.assertInvisible(pad("mailOpstellen"));
    }

    @Test
    void mailPagina_toontGegevensEnInhoudInEenBeveiligdeIframeEnLegtInzageVast() {
        UUID dossierId = maakIngediendDossier();
        ListDossierMailDto mail = dossierAdministrationService.findMails(dossierId).getFirst();

        tester.startPage(DossierMailDetailPage.class, DossierMailDetailPage.parametersVoor(dossierId, mail.id()));

        tester.assertRenderedPage(DossierMailDetailPage.class);
        assertThat(tester.getLastResponseAsString())
                .contains("Wij hebben uw aanvraag ontvangen")
                .contains(mail.ontvanger())
                .contains("Er is nog geen poging gedaan")
                // zonder allow-scripts: de inhoud van de mail kan geen scripts uitvoeren
                .contains("sandbox=\"allow-same-origin\"")
                .doesNotContain("allow-scripts")
                // dossier-mail-inhoud.js maakt het iframe zo hoog als de inhoud
                .contains("class=\"dossier-mail-inhoud\"", "dossier-mail-inhoud-ver-", "DossierMailDetailPage-ver-")
                // de HTML van de mail staat veilig als attribuutwaarde, niet als markup in de beheerpagina
                .contains("srcdoc=\"&lt;!DOCTYPE html&gt;")
                .contains("Kwik van Willegenburgh");
        assertThat(dossierInzageRepository.findByDossierUuidAndActie(dossierId, InzageActie.EMAIL_BEKEKEN))
                .hasSize(1);
    }

    @Test
    void mailPagina_toontBijOpnieuwLadenDeActueleStatus() {
        UUID dossierId = maakIngediendDossier();
        ListDossierMailDto mail = dossierAdministrationService.findMails(dossierId).getFirst();
        tester.startPage(DossierMailDetailPage.class, DossierMailDetailPage.parametersVoor(dossierId, mail.id()));
        assertThat(tester.getLastResponseAsString()).contains("In wacht", "Er is nog geen poging gedaan");

        dossierMailService.verwerkOpenstaandeMails();
        // dezelfde pagina-instantie opnieuw renderen, zoals de browser doet bij een URL met ?versie
        tester.startPage(tester.getLastRenderedPage());

        assertThat(tester.getLastResponseAsString())
                .contains("Verzonden", "Geslaagd")
                .doesNotContain("Er is nog geen poging gedaan");
        assertPaginaSerialiseerbaar();
    }

    @Test
    void mailPagina_ververstDeVerzendingTotDeMailVerstuurdIs_zonderExtraInzage() {
        UUID dossierId = maakIngediendDossier();
        ListDossierMailDto mail = dossierAdministrationService.findMails(dossierId).getFirst();
        tester.startPage(DossierMailDetailPage.class, DossierMailDetailPage.parametersVoor(dossierId, mail.id()));
        Page pagina = tester.getLastRenderedPage();
        AbstractAjaxTimerBehavior timer = pagina.getBehaviors(AbstractAjaxTimerBehavior.class).getFirst();
        assertThat(timer.isStopped()).isFalse();
        assertThat(tester.getLastResponseAsString()).contains("Wicket.Timer");

        dossierMailService.verwerkOpenstaandeMails();
        tester.executeBehavior(timer);

        assertThat(tester.getLastResponseAsString())
                .contains("Verzonden", "Geslaagd")
                .doesNotContain("Er is nog geen poging gedaan");
        assertThat(timer.isStopped()).isTrue();
        assertThat(dossierInzageRepository.findByDossierUuidAndActie(dossierId, InzageActie.EMAIL_BEKEKEN))
                .hasSize(1);
    }

    @Test
    void mailPagina_ververstNietAlsDeMailAlVerstuurdIs() {
        UUID dossierId = maakIngediendDossier();
        ListDossierMailDto mail = dossierAdministrationService.findMails(dossierId).getFirst();
        dossierMailService.verwerkOpenstaandeMails();

        tester.startPage(DossierMailDetailPage.class, DossierMailDetailPage.parametersVoor(dossierId, mail.id()));

        Page pagina = tester.getLastRenderedPage();
        assertThat(pagina.getBehaviors(AbstractAjaxTimerBehavior.class))
                .allMatch(AbstractAjaxTimerBehavior::isStopped);
        assertThat(tester.getLastResponseAsString()).doesNotContain("Wicket.Timer");
    }

    @Test
    void mailPagina_metOnbekendeMail_gaatTerugNaarHetDossier() {
        UUID dossierId = maakIngediendDossier();

        tester.startPage(DossierMailDetailPage.class, DossierMailDetailPage.parametersVoor(dossierId, 987654321L));

        tester.assertRenderedPage(DossierDetailPage.class);
    }

    private UUID maakIngediendDossier() {
        UUID dossierId = testData.maakCompleetDossier();
        for (int volgorde : new int[]{1, 2}) {
            long versie = marriageIntakeService.findPartnerGegevens(dossierId).stream()
                    .filter(partner -> partner.volgorde() == volgorde)
                    .findFirst().orElseThrow().versie();
            marriageIntakeService.slaContactGegevensOp(dossierId, volgorde, versie, null,
                    new Emailadres("partner" + volgorde + "@example.com"));
        }
        marriageIntakeService.dienIn(dossierId);
        return dossierId;
    }
}
