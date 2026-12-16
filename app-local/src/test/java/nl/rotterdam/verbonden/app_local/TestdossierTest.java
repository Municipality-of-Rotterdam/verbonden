package nl.rotterdam.verbonden.app_local;

import io.zonky.test.db.AutoConfigureEmbeddedDatabase;
import nl.rotterdam.verbonden.core.WicketApplication;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierDetailPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.remote_local.MockTestpersonen;
import nl.rotterdam.verbonden.remote_local.features.testdossier.CreateTestdossierDto;
import nl.rotterdam.verbonden.remote_local.features.testdossier.TestdossierService;
import nl.rotterdam.verbonden.remote_local.features.testdossier.TestdossierStatus;
import nl.rotterdam.verbonden.remote_local.features.testdossier.ui.TestdossierPage;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.util.tester.FormTester;
import org.apache.wicket.util.tester.WicketTester;
import org.apache.wicket.util.visit.IVisit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static io.zonky.test.db.AutoConfigureEmbeddedDatabase.DatabaseProvider.EMBEDDED;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lokaal in één stap een testdossier maken, met vrije testpersonen uit de mock-BRP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureEmbeddedDatabase(provider = EMBEDDED)
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class TestdossierTest {

    @Autowired
    private TestdossierService testdossierService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private WicketApplication application;

    @Test
    void mockBrp_kentGenoegTestpersonenMetEenGeldigBsn() {
        assertThat(MockTestpersonen.personen()).hasSizeGreaterThanOrEqualTo(100);
        assertThat(MockTestpersonen.personen().keySet()).allMatch(bsn -> bsn.startsWith("9999"));
    }

    @Test
    void compleetDossier_isVoorElkeCeremonieCompleetMetTweePartners() {
        for (IntakeMarriageTypeDto huwelijkstype : testdossierService.findAllHuwelijkstypen()) {
            UUID dossierId = maak(huwelijkstype.id(), TestdossierStatus.CONCEPT_COMPLEET, false);

            DossierSamenvattingDto dossier = marriageIntakeService.findByDossierId(dossierId);
            assertThat(dossier.ontbrekendeOnderdelen()).as(huwelijkstype.titel()).isEmpty();
            assertThat(dossier.status()).isEqualTo(DossierStatus.CONCEPT);
            assertThat(marriageIntakeService.findPartnerGegevens(dossierId)).hasSize(2);
        }
    }

    @Test
    void incompleetDossier_misstNogOnderdelen() {
        UUID dossierId = maak(gratisCeremonie(), TestdossierStatus.CONCEPT_INCOMPLEET, false);

        assertThat(marriageIntakeService.findByDossierId(dossierId).compleet()).isFalse();
    }

    @Test
    void ingediendDossier_isIngediend() {
        UUID dossierId = maak(gratisCeremonie(), TestdossierStatus.INGEDIEND, false);

        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void gratisCeremonieMetInternationaleAkte_kostGeld() {
        UUID gratis = maak(gratisCeremonie(), TestdossierStatus.CONCEPT_COMPLEET, false);
        UUID metAkte = maak(gratisCeremonie(), TestdossierStatus.CONCEPT_COMPLEET, true);

        assertThat(marriageIntakeService.findByDossierId(gratis).totalPrijs().isPositive()).isFalse();
        assertThat(marriageIntakeService.findByDossierId(metAkte).totalPrijs().isPositive()).isTrue();
    }

    @Test
    void elkTestdossier_krijgtAndereVrijePartners() {
        Set<String> bsns = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            UUID dossierId = maak(gratisCeremonie(), TestdossierStatus.CONCEPT_COMPLEET, false);
            List<PartnerGegevensDto> partners = marriageIntakeService.findPartnerGegevens(dossierId);
            partners.forEach(partner -> bsns.add(partner.bsn().getValue()));
        }
        assertThat(bsns).hasSize(6);
    }

    @Test
    void pagina_maaktHetDossierEnToontHetInBeheer() {
        WicketTester tester = new WicketTester(application);
        tester.startPage(TestdossierPage.class);
        tester.assertRenderedPage(TestdossierPage.class);

        String formulier = tester.getLastRenderedPage().visitChildren(Form.class,
                (Form<?> f, IVisit<String> visit) -> visit.stop(f.getPageRelativePath()));
        FormTester form = tester.newFormTester(formulier);
        // Zoals een browser: anders weigert Wicket's CSRF-bescherming de POST.
        tester.getRequest().setHeader("Origin", "http://localhost");
        form.submit("maken");

        tester.assertNoErrorMessage();
        tester.assertRenderedPage(DossierDetailPage.class);
    }

    private UUID maak(long huwelijkstypeId, TestdossierStatus status, boolean internationaleAkte) {
        return testdossierService.createTestdossier(
                new CreateTestdossierDto(huwelijkstypeId, status, internationaleAkte));
    }

    private long gratisCeremonie() {
        return testdossierService.findAllHuwelijkstypen().stream()
                .filter(t -> !t.prijs().isPositive())
                .map(IntakeMarriageTypeDto::id)
                .findFirst()
                .orElseThrow();
    }
}
