package nl.rotterdam.verbonden.core.features.location_administration.ui;

import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateLocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.tester.FormTester;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Een beheerder die een tweede vrije locatie probeert te maken, krijgt een melding op het formulier in plaats van
 * een foutpagina.
 */
@WithMockUser(username = "beheerder", roles = Roles.BEHEER)
@Transactional
class VrijeLocatieBeheerPaginaTest extends BaseWicketTest {

    private static final String MELDING = "Er is al een vrije locatie";

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Test
    void nieuweLocatieAlsVrijeLocatie_toontEenMelding() {
        tester.startPage(LocationCreatePage.class);
        FormTester form = formTester("locatieForm");
        form.setValue(veld("locatieForm", "naam"), "Tweede vrije locatie");
        form.setValue(veld("locatieForm", "vrijeLocatie"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("locatieForm", "opslaan"));

        tester.assertRenderedPage(LocationCreatePage.class);
        assertThat(tester.getLastResponseAsString()).contains(MELDING);
        assertThat(locationAdministrationService.findAllLocaties())
                .filteredOn(ListLocatieDto::vrijeLocatie)
                .hasSize(1);
    }

    @Test
    void bestaandeLocatieVrijMaken_toontEenMelding() {
        long zaalId = locationAdministrationService.create(
                new CreateLocatieDto("Zaal", null, "Omschrijving", null, false));

        tester.startPage(LocationUpdatePage.class, new PageParameters().add("id", zaalId));
        FormTester form = formTester("locatieForm");
        form.setValue(veld("locatieForm", "vrijeLocatie"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("locatieForm", "opslaan"));

        tester.assertRenderedPage(LocationUpdatePage.class);
        assertThat(tester.getLastResponseAsString()).contains(MELDING);
        assertThat(locationAdministrationService.findById(zaalId).orElseThrow().vrijeLocatie()).isFalse();
    }
}
