package nl.rotterdam.verbonden.core.features.dossier_mail.application;

import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import nl.rotterdam.verbonden.core.config.MailConfig;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailPogingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.InzageActie;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierInzageRepository;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.DossierMailPogingStatus;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.DossierMailStatus;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.CreateHandmatigeDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.HandmatigeMailBijlageDto;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.DossierMailType;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.ChangeIntakeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.OpvangendeMailSender;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossierMailIntegrationTest {

    private static final LocalDate DAG = LocalDate.of(2026, 10, 26);
    private static final LocalDateTime NU = DAG.atTime(12, 0);
    private static final String PARTNER_1 = "partner1@example.com";
    private static final String PARTNER_2 = "partner2@example.com";

    @Autowired
    private DossierMailService dossierMailService;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private DossierInzageRepository dossierInzageRepository;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private InstelbareKlok klok;

    @Autowired
    private OpvangendeMailSender mailSender;

    @Autowired
    private MailConfig mailConfig;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void zetKlokVast() {
        klok.zetOp(DAG);
        mailSender.reset();
        mailConfig.setAntwoordAdres("kcc2@rotterdam.nl");
    }

    @AfterEach
    void zetKlokTerug() {
        klok.zetTerug();
        mailConfig.setAntwoordAdres(null);
    }

    @Test
    void dienIn_legtEenBevestigingsmailPerPartnerVast() {
        UUID dossierId = maakIngediendDossier(PARTNER_1, PARTNER_2);

        List<ListDossierMailDto> mails = dossierAdministrationService.findMails(dossierId);

        assertThat(mails).extracting(ListDossierMailDto::ontvanger).containsExactlyInAnyOrder(PARTNER_1, PARTNER_2);
        assertThat(mails).allSatisfy(mail -> {
            assertThat(mail.onderwerp()).isEqualTo("Bevestiging melding huwelijk");
            assertThat(mail.status()).isEqualTo(DossierMailStatus.IN_WACHT);
            assertThat(mail.aantalPogingen()).isZero();
            assertThat(mail.aangemaaktOp()).isEqualTo(NU);
        });

        DossierMailDto detail = dossierAdministrationService.findMail(dossierId, mails.getFirst().id());
        var partners = marriageIntakeService.findPartnerGegevens(dossierId);
        CeremonieSoort soort = marriageIntakeService.findByDossierId(dossierId).ceremonieSoort();
        String huwelijkstype = marriageIntakeService.findAllMarriageTypes().stream()
                .filter(type -> type.soort() == soort)
                .map(IntakeMarriageTypeDto::titel)
                .findFirst().orElseThrow();
        assertThat(detail.afzender()).isEqualTo("Gemeente Rotterdam <noreply@rotterdam.nl>");
        assertThat(detail.inhoud())
                .contains("Kwik van Willegenburgh", "Kwek van Willegenburgh", "Wat gebeurt er nu?")
                .contains("Soort ceremonie</td>")
                .contains("<td>" + huwelijkstype + "</td>")
                // De gratis ceremonie toont wel de prijs 0; er is geen totaalbedrag.
                .doesNotContain("Kosten trouwlocatie", "Totaalbedrag", "€")
                .contains("Kosten ceremonie</td>", "Aantal aanwezigen")
                .contains("Beste " + eigenNaam(partners.get(0)) + " en " + eigenNaam(partners.get(1)) + ",")
                .contains("<li>" + eigenNaam(partners.get(0)) + "<br>Gekozen naamgebruik na de ceremonie: "
                                + naamMetKeuze(dossierId, 1) + "</li>",
                        "<li>" + eigenNaam(partners.get(1)) + "<br>Gekozen naamgebruik na de ceremonie: "
                                + naamMetKeuze(dossierId, 2) + "</li>")
                .doesNotContain("Beste " + naamMetKeuze(dossierId, 2))
                .contains("https://concern.ir.rotterdam.nl/verbonden", "Aantal aanwezigen", "Kosten ceremonie",
                        "14 010", "kcc2@rotterdam.nl")
                .doesNotContain("{{");
        assertThat(mailSender.berichten()).isEmpty();
    }

    @Test
    void dienIn_geregistreerdPartnerschap_gebruiktPassendOnderwerp() {
        UUID dossierId = maakIngediendDossier(RegistratieType.GEREGISTREERD_PARTNERSCHAP, PARTNER_1);

        ListDossierMailDto mail = dossierAdministrationService.findMails(dossierId).getFirst();
        DossierMailDto detail = dossierAdministrationService.findMail(dossierId, mail.id());

        assertThat(mail.onderwerp()).isEqualTo("Bevestiging melding geregistreerd partnerschap");
        assertThat(detail.inhoud())
                .contains("U gaat een geregistreerd partnerschap aan.")
                .contains("Aantal aanwezigen", "https://concern.ir.rotterdam.nl/verbonden");
    }

    @Test
    void verwerkOpenstaandeMails_verstuurtEenBerichtPerPartnerEnLegtDePogingVast() throws Exception {
        UUID dossierId = maakIngediendDossier(PARTNER_1, PARTNER_2);

        assertThat(dossierMailService.verwerkOpenstaandeMails()).isEqualTo(2);

        assertThat(mailSender.berichten()).hasSize(2);
        assertThat(mailSender.berichten())
                .extracting(bericht -> ((InternetAddress) bericht.getRecipients(Message.RecipientType.TO)[0]).getAddress())
                .containsExactlyInAnyOrder(PARTNER_1, PARTNER_2);
        for (MimeMessage bericht : mailSender.berichten()) {
            assertThat(bericht.getRecipients(Message.RecipientType.TO)).hasSize(1);
            assertThat(bericht.getFrom()[0].toString()).isEqualTo("Gemeente Rotterdam <noreply@rotterdam.nl>");
            assertThat(bericht.getSubject()).isEqualTo("Bevestiging melding huwelijk");
            bericht.saveChanges();
            assertThat(bericht.getContentType()).contains("text/html");
        }

        for (ListDossierMailDto mail : dossierAdministrationService.findMails(dossierId)) {
            assertThat(mail.status()).isEqualTo(DossierMailStatus.VERZONDEN);
            assertThat(mail.volgendePogingOp()).isNull();
            assertThat(pogingen(dossierId, mail.id()))
                    .extracting(DossierMailPogingDto::status)
                    .containsExactly(DossierMailPogingStatus.GESLAAGD);
        }

        assertThat(dossierMailService.verwerkOpenstaandeMails()).isZero();
        assertThat(mailSender.berichten()).hasSize(2);
    }

    @Test
    void verwerkOpenstaandeMails_bijStoring_probeertOpnieuwMetBackOffEnGeeftOpNaMaxPogingen() {
        UUID dossierId = maakIngediendDossier(PARTNER_1);
        mailSender.faalAltijdMet(new MailSendException("Mailserver niet bereikbaar"));
        long mailId = dossierAdministrationService.findMails(dossierId).getFirst().id();

        assertThat(dossierMailService.verwerkOpenstaandeMails()).isEqualTo(1);
        ListDossierMailDto na1 = dossierAdministrationService.findMails(dossierId).getFirst();
        assertThat(na1.status()).isEqualTo(DossierMailStatus.IN_WACHT);
        assertThat(na1.volgendePogingOp()).isEqualTo(NU.plusMinutes(1));

        // Nog niet aan de beurt
        assertThat(dossierMailService.verwerkOpenstaandeMails()).isZero();

        // De wachttijd verdubbelt na elke poging: 1, 2, 4 en 8 minuten
        for (int dag = 1; dag <= 3; dag++) {
            klok.zetOp(DAG.plusDays(dag));
            assertThat(dossierMailService.verwerkOpenstaandeMails()).isEqualTo(1);
            assertThat(dossierAdministrationService.findMails(dossierId).getFirst().volgendePogingOp())
                    .isEqualTo(NU.plusDays(dag).plusMinutes(1L << dag));
        }

        klok.zetOp(DAG.plusDays(4));
        assertThat(dossierMailService.verwerkOpenstaandeMails()).isEqualTo(1);
        ListDossierMailDto laatste = dossierAdministrationService.findMails(dossierId).getFirst();
        assertThat(laatste.status()).isEqualTo(DossierMailStatus.MISLUKT);
        assertThat(laatste.volgendePogingOp()).isNull();
        assertThat(laatste.aantalPogingen()).isEqualTo(5);
        assertThat(laatste.laatstePogingOp()).isEqualTo(DAG.plusDays(4).atTime(12, 0));

        klok.zetOp(DAG.plusDays(5));
        assertThat(dossierMailService.verwerkOpenstaandeMails()).isZero();

        List<DossierMailPogingDto> pogingen = pogingen(dossierId, mailId);
        assertThat(pogingen).extracting(DossierMailPogingDto::volgnummer).containsExactly(1, 2, 3, 4, 5);
        assertThat(pogingen).extracting(DossierMailPogingDto::status)
                .containsOnly(DossierMailPogingStatus.MISLUKT);
        assertThat(pogingen.getFirst().foutmelding()).contains("Mailserver niet bereikbaar");
    }

    @Test
    void verwerkOpenstaandeMails_alsDeMailserverHerstelt_wordtDeMailAlsnogVerzonden() {
        UUID dossierId = maakIngediendDossier(PARTNER_1);
        mailSender.faalEenKeerMet(new MailSendException("Mailserver niet bereikbaar"));
        long mailId = dossierAdministrationService.findMails(dossierId).getFirst().id();

        dossierMailService.verwerkOpenstaandeMails();
        klok.zetOp(DAG.plusDays(1));
        dossierMailService.verwerkOpenstaandeMails();

        assertThat(dossierAdministrationService.findMails(dossierId).getFirst().status())
                .isEqualTo(DossierMailStatus.VERZONDEN);
        assertThat(pogingen(dossierId, mailId)).extracting(DossierMailPogingDto::status)
                .containsExactly(DossierMailPogingStatus.MISLUKT, DossierMailPogingStatus.GESLAAGD);
        assertThat(mailSender.berichten()).hasSize(1);
    }

    @Test
    void verwerkOpenstaandeMails_alsEenAdresWordtAfgewezen_wordtAlleenDieMailNietOpnieuwGeprobeerd() {
        UUID dossierId = maakIngediendDossier(PARTNER_1, PARTNER_2);
        mailSender.weigerAdres(PARTNER_2);

        assertThat(dossierMailService.verwerkOpenstaandeMails()).isEqualTo(2);

        ListDossierMailDto afgewezen = mailAan(dossierId, PARTNER_2);
        assertThat(afgewezen.status()).isEqualTo(DossierMailStatus.MISLUKT);
        assertThat(afgewezen.aantalPogingen()).isEqualTo(1);
        assertThat(afgewezen.volgendePogingOp()).isNull();
        assertThat(pogingen(dossierId, afgewezen.id()).getFirst().foutmelding()).contains("550 user unknown");

        assertThat(mailAan(dossierId, PARTNER_1).status()).isEqualTo(DossierMailStatus.VERZONDEN);
        assertThat(mailSender.berichten()).hasSize(1);

        klok.zetOp(DAG.plusDays(1));
        assertThat(dossierMailService.verwerkOpenstaandeMails()).isZero();
    }

    @Test
    void dienIn_zonderEmailadressen_legtMislukteMailVast() {
        UUID dossierId = maakIngediendDossier();

        List<ListDossierMailDto> mails = dossierAdministrationService.findMails(dossierId);

        assertThat(mails).hasSize(1);
        ListDossierMailDto mail = mails.getFirst();
        assertThat(mail.status()).isEqualTo(DossierMailStatus.MISLUKT);
        assertThat(mail.ontvanger()).isNull();
        assertThat(mail.aantalPogingen()).isEqualTo(1);
        assertThat(dossierMailService.verwerkOpenstaandeMails()).isZero();
        assertThat(mailSender.berichten()).isEmpty();
    }

    @Test
    void mailserverHeeftStandaardTimeouts() {
        assertThat(mailSender.getJavaMailProperties())
                .containsEntry("mail.smtp.connectiontimeout", "10000")
                .containsEntry("mail.smtp.timeout", "10000")
                .containsEntry("mail.smtp.writetimeout", "10000");
    }

    @Test
    void findMail_legtInzageVast_enWeigertEenMailVanEenOnbekendDossier() {
        UUID dossierId = maakIngediendDossier(PARTNER_1);
        long mailId = dossierAdministrationService.findMails(dossierId).getFirst().id();

        dossierAdministrationService.findMail(dossierId, mailId);

        assertThat(dossierInzageRepository.findByDossierUuidAndActie(dossierId, InzageActie.EMAIL_BEKEKEN))
                .hasSize(1);
        assertThatThrownBy(() -> dossierAdministrationService.findMail(UUID.randomUUID(), mailId))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void handmatig_plaatstEenSnapshotPerOntvangerInDeWachtrij_enVerstuurtVeiligeBijlagen() throws Exception {
        UUID dossierId = testData.maakCompleetDossier();
        zetEmailadres(dossierId, 1, PARTNER_1);
        zetEmailadres(dossierId, 2, PARTNER_2);
        byte[] inhoud = "%PDF-test".getBytes(StandardCharsets.UTF_8);
        var bijlage = new HandmatigeMailBijlageDto("C:\\map\\document.pdf", "text/html", inhoud);
        dossierMailService.verstuurHandmatig(dossierId, new CreateHandmatigeDossierMailDto(
                "Vraag", "<script>alert(1)</script>\nTweede regel", List.of(bijlage), List.of(PARTNER_1, PARTNER_2)));

        var mails = dossierAdministrationService.findMails(dossierId);
        assertThat(mails).extracting(ListDossierMailDto::ontvanger).containsExactlyInAnyOrder(PARTNER_1, PARTNER_2);
        assertThat(mails).allSatisfy(mail -> {
            assertThat(mail.type()).isEqualTo(DossierMailType.HANDMATIG);
            DossierMailDto detail = dossierAdministrationService.findMail(dossierId, mail.id());
            assertThat(detail.medewerker()).isEqualTo("medewerker");
            assertThat(detail.inhoud()).contains("&lt;script&gt;", "&lt;/script&gt;<br>\nTweede regel")
                    .doesNotContain("<script>", "pre-wrap");
        });
        assertThat(jdbcTemplate.queryForObject("select count(*) from dossier_mail_bijlagen b "
                + "join huwelijksdossiers d on d.id = b.dossier_id where d.uuid = ?", Long.class, dossierId))
                .isEqualTo(1);
        assertThat(dossierInzageRepository.findByDossierUuidAndActie(dossierId, InzageActie.EMAIL_AANGEBODEN))
                .singleElement().satisfies(audit -> assertThat(audit.getMedewerker()).isEqualTo("medewerker"));
        assertThat(dossierInzageRepository.findByDossierUuidAndActie(dossierId, InzageActie.EMAIL_VERSTUURD)).isEmpty();

        mailSender.faalEenKeerMet(new MailSendException("tijdelijke storing"));
        assertThat(dossierMailService.verwerkOpenstaandeMails()).isEqualTo(2);
        assertThat(dossierInzageRepository.findByDossierUuidAndActie(dossierId, InzageActie.EMAIL_VERSTUURD)).hasSize(1);
        klok.zetOp(DAG.plusDays(1));
        assertThat(dossierMailService.verwerkOpenstaandeMails()).isEqualTo(1);
        assertThat(dossierInzageRepository.findByDossierUuidAndActie(dossierId, InzageActie.EMAIL_VERSTUURD))
                .hasSize(2).allSatisfy(audit -> assertThat(audit.getMedewerker()).isEqualTo("medewerker"));
        assertThat(mailSender.berichten()).hasSize(2);
        for (MimeMessage bericht : mailSender.berichten()) {
            bericht.saveChanges();
            Multipart delen = (Multipart) bericht.getContent();
            var bestand = delen.getBodyPart(1);
            assertThat(bestand.getFileName()).isEqualTo("document.pdf");
            assertThat(bestand.getContentType()).startsWith("application/pdf");
            assertThat(bestand.getInputStream().readAllBytes()).isEqualTo("%PDF-test".getBytes(StandardCharsets.UTF_8));
            assertThat(bericht.getRecipients(Message.RecipientType.TO)).hasSize(1);
        }
    }

    @Test
    void handmatig_weigertOntbrekendeOfGewijzigdeOntvangersZonderMailOfAudit() {
        UUID dossierId = testData.maakCompleetDossier();
        var leeg = new CreateHandmatigeDossierMailDto("Onderwerp", "Bericht", List.of(), List.of());
        assertThatThrownBy(() -> dossierMailService.verstuurHandmatig(dossierId, leeg))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("e-mailadres");
        zetEmailadres(dossierId, 1, PARTNER_1);
        var verouderd = new CreateHandmatigeDossierMailDto("Onderwerp", "Bericht", List.of(), List.of(PARTNER_2));
        assertThatThrownBy(() -> dossierMailService.verstuurHandmatig(dossierId, verouderd))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("gewijzigd");
        assertThat(dossierAdministrationService.findMails(dossierId)).isEmpty();
        assertThat(dossierInzageRepository.findByDossierUuidAndActie(dossierId, InzageActie.EMAIL_AANGEBODEN)).isEmpty();
    }

    @Test
    void handmatig_weigertAdressenDieNietVanDePartnersZijn() {
        UUID dossierId = testData.maakCompleetDossier();
        zetEmailadres(dossierId, 1, PARTNER_1);
        var extern = new CreateHandmatigeDossierMailDto("Onderwerp", "Bericht", List.of(),
                List.of(PARTNER_1, "extern@example.com"));
        assertThatThrownBy(() -> dossierMailService.verstuurHandmatig(dossierId, extern))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("gewijzigd");
        assertThat(dossierAdministrationService.findMails(dossierId)).isEmpty();
    }

    @Test
    void handmatig_dedupliceertEnBewaartOntvangerBijLatereContactwijziging() throws Exception {
        UUID dossierId = testData.maakCompleetDossier();
        zetEmailadres(dossierId, 1, PARTNER_1);
        zetEmailadres(dossierId, 2, PARTNER_1);
        dossierMailService.verstuurHandmatig(dossierId,
                new CreateHandmatigeDossierMailDto("Onderwerp", "Bericht", List.of(), List.of(PARTNER_1)));
        zetEmailadres(dossierId, 1, PARTNER_2);
        assertThat(dossierMailService.verwerkOpenstaandeMails()).isEqualTo(1);
        assertThat(mailSender.berichten()).hasSize(1);
        assertThat(((InternetAddress) mailSender.berichten().getFirst()
                .getRecipients(Message.RecipientType.TO)[0]).getAddress()).isEqualTo(PARTNER_1);
    }

    @Test
    void handmatig_valideertBerichtEnBijlagenOpDeServer() {
        UUID dossierId = testData.maakCompleetDossier();
        zetEmailadres(dossierId, 1, PARTNER_1);
        List<CreateHandmatigeDossierMailDto> ongeldigeBerichten = List.of(
                new CreateHandmatigeDossierMailDto("x\r\nBcc: x", "tekst", List.of(), List.of(PARTNER_1)),
                new CreateHandmatigeDossierMailDto(" ", "tekst", List.of(), List.of(PARTNER_1)),
                new CreateHandmatigeDossierMailDto("x", " ", List.of(), List.of(PARTNER_1)),
                new CreateHandmatigeDossierMailDto("x", "tekst", List.of(
                        new HandmatigeMailBijlageDto("x\r\n.pdf", "application/pdf", "%PDF-".getBytes())), List.of(PARTNER_1)),
                new CreateHandmatigeDossierMailDto("x", "tekst", List.of(
                        new HandmatigeMailBijlageDto("x.pdf", "application/pdf", "niet pdf".getBytes())), List.of(PARTNER_1)),
                new CreateHandmatigeDossierMailDto("x", "tekst", List.of(
                        new HandmatigeMailBijlageDto("x.exe", "application/pdf", "%PDF-".getBytes())), List.of(PARTNER_1)),
                new CreateHandmatigeDossierMailDto("x", "tekst",
                        java.util.Collections.nCopies(11, new HandmatigeMailBijlageDto("x.pdf", "", "%PDF-".getBytes())),
                        List.of(PARTNER_1)),
                new CreateHandmatigeDossierMailDto("x", "tekst", List.of(
                        new HandmatigeMailBijlageDto("x.txt", "", new byte[15 * 1024 * 1024 + 1])), List.of(PARTNER_1)));
        for (var bericht : ongeldigeBerichten) {
            assertThatThrownBy(() -> dossierMailService.verstuurHandmatig(dossierId, bericht))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(dossierAdministrationService.findMails(dossierId)).isEmpty();
    }

    @Test
    void handmatig_controleertMedewerkersrolOokBuitenDeUi() {
        UUID dossierId = testData.maakCompleetDossier();
        zetEmailadres(dossierId, 1, PARTNER_1);
        var dto = new CreateHandmatigeDossierMailDto("Onderwerp", "Bericht", List.of(), List.of(PARTNER_1));
        var context = SecurityContextHolder.getContext();
        var oorspronkelijk = context.getAuthentication();
        try {
            for (String rol : List.of(Roles.BABS, Roles.PLANNER, Roles.WERKVERDELER, "BURGER")) {
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        "niet-bevoegd", "nvt", List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
                assertThatThrownBy(() -> dossierMailService.verstuurHandmatig(dossierId, dto))
                        .isInstanceOf(AccessDeniedException.class);
            }
            context.setAuthentication(null);
            assertThatThrownBy(() -> dossierMailService.verstuurHandmatig(dossierId, dto))
                    .isInstanceOf(AccessDeniedException.class);
            for (String rol : List.of(Roles.MEDEWERKER, Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER)) {
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        rol, "nvt", List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
                dossierMailService.verstuurHandmatig(dossierId, dto);
            }
        } finally {
            context.setAuthentication(oorspronkelijk);
        }
        assertThat(dossierAdministrationService.findMails(dossierId)).hasSize(4);
    }

    private String naamMetKeuze(UUID dossierId, int volgorde) {
        var partner = marriageIntakeService.findPartnerGegevens(dossierId).stream()
                .filter(p -> p.volgorde() == volgorde).findFirst().orElseThrow();
        return partner.voornamen() + " " + partner.gekozenAchternaam();
    }

    private static String eigenNaam(PartnerGegevensDto partner) {
        return partner.voornamen() + " " + partner.achternaam();
    }

    private List<DossierMailPogingDto> pogingen(UUID dossierId, long mailId) {
        return dossierAdministrationService.findMail(dossierId, mailId).pogingen();
    }

    private ListDossierMailDto mailAan(UUID dossierId, String ontvanger) {
        return dossierAdministrationService.findMails(dossierId).stream()
                .filter(mail -> ontvanger.equals(mail.ontvanger()))
                .findFirst().orElseThrow();
    }

    /** Een ingediend dossier; partner 1, 2, ... krijgen de opgegeven e-mailadressen, op volgorde. */
    private UUID maakIngediendDossier(String... emailadressen) {
        return maakIngediendDossier(RegistratieType.HUWELIJK, emailadressen);
    }

    private UUID maakIngediendDossier(RegistratieType registratieType, String... emailadressen) {
        UUID dossierId = testData.maakCompleetDossier();
        if (registratieType != RegistratieType.HUWELIJK) {
            IntakeMarriageTypeDto huwelijkstype = marriageIntakeService.findAllMarriageTypes().stream()
                    .filter(type -> type.soort() == CeremonieSoort.KLEIN)
                    .findFirst()
                    .orElseThrow();
            marriageIntakeService.updateIntake(dossierId, new ChangeIntakeDto(registratieType,
                    huwelijkstype.id(), huwelijkstype.locatieId()));
        }
        for (int i = 0; i < emailadressen.length; i++) {
            zetEmailadres(dossierId, i + 1, emailadressen[i]);
        }
        marriageIntakeService.dienIn(dossierId);
        return dossierId;
    }

    private void zetEmailadres(UUID dossierId, int volgorde, String emailadres) {
        long versie = marriageIntakeService.findPartnerGegevens(dossierId).stream()
                .filter(partner -> partner.volgorde() == volgorde)
                .findFirst().orElseThrow().versie();
        marriageIntakeService.slaContactGegevensOp(dossierId, volgorde, versie, null, new Emailadres(emailadres));
    }
}
