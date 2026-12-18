package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBaliebetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBetaalmutatieDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierDetailPage.prijs;
import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
class DossierKostenPaginaTest extends BaseWicketTest {

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private CompleetDossierTestData testData;

    @TempDir
    private Path tempDir;

    @Test
    void totaal_teltHandmatigeBetaalmutatiesMeeEnToontDeVerdeling() throws IOException {
        UUID dossierId = ingediendDossier();
        Bedrag totaalPrijs = dossierAdministrationService.findDetail(dossierId).totaalPrijs();
        dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Trouwboekje Luxe (bijbesteld)", Bedrag.of("25.00")));
        dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Extra kopie akte", Bedrag.of("0.60")));

        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.KOSTEN));

        tester.assertLabel(pad("totaalPrijs"), prijs(totaalPrijs.plus(Bedrag.of("25.60"))));
        tester.assertVisible(pad("totaalVerdeling"));
        assertThat(tester.getComponentFromLastRenderedPage(pad("totaalVerdeling")).getDefaultModelObject())
                .isEqualTo("(" + prijs(totaalPrijs) + " voor ceremonie, locatie en extra's + "
                        + prijs(Bedrag.of("25.60")) + " voor handmatige betaalmutaties)");
        assertPaginaSerialiseerbaar();
    }

    @Test
    void zonderBetaalmutaties_geenVerdeling() throws IOException {
        UUID dossierId = ingediendDossier();
        Bedrag totaalPrijs = dossierAdministrationService.findDetail(dossierId).totaalPrijs();

        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.KOSTEN));

        tester.assertLabel(pad("totaalPrijs"), prijs(totaalPrijs));
        tester.assertInvisible(pad("totaalVerdeling"));
        assertThat(tester.getLastResponseAsString()).doesNotContain("voor handmatige betaalmutaties");
    }

    private UUID ingediendDossier() throws IOException {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        Path pdf = tempDir.resolve("kassabon.pdf");
        Files.writeString(pdf, "%PDF-1.7 kassabon", StandardCharsets.US_ASCII);
        dossierAdministrationService.createBaliebetaling(dossierId,
                new CreateBaliebetalingDto("kassabon.pdf", Files.readAllBytes(pdf)));
        return dossierId;
    }
}
