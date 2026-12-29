package nl.rotterdam.verbonden.core.features.location_administration.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateLocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.tester.FormTester;
import org.apache.wicket.util.tester.TagTester;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class BeschikbaarheidBeheerPaginaTest extends BaseWicketTest {

    private static final String FORM = "beschikbaarheidForm";

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Test
    void aanmaakPagina_maaktBeschikbaarheidAanMetIngevuldeDuur() {
        long locatieId = locationAdministrationService.create(new CreateLocatieDto(
                "Testzaal", null, null, null, false));
        tester.startPage(BeschikbaarheidCreatePage.class, new PageParameters().add("locatieId", locatieId));

        FormTester form = formTester(FORM);
        form.select(veld(FORM, "ceremonieSoort"), CeremonieSoort.KLEIN.ordinal());
        form.select(veld(FORM, "dagVanDeWeek"), DayOfWeek.TUESDAY.ordinal());
        form.setValue(veld(FORM, "startTijd"), "09:00");
        form.setValue(veld(FORM, "eindTijd"), "12:00");
        form.setValue(veld(FORM, "duurInMinuten"), "45");
        form.setValue(veld(FORM, "prijs"), "150");
        form.setValue(veld(FORM, "ingangsdatum"), "2027-01-01");
        form.setValue(veld(FORM, "einddatum"), "2027-12-31");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld(FORM, "opslaan"));

        tester.assertNoErrorMessage();
        tester.assertRenderedPage(LocationUpdatePage.class);
        List<ListBeschikbaarheidDto> beschikbaarheden = locationAdministrationService.findBeschikbaarheden(locatieId);
        assertThat(beschikbaarheden).singleElement().satisfies(b -> {
            assertThat(b.ceremonieSoort()).isEqualTo(CeremonieSoort.KLEIN);
            assertThat(b.dagVanDeWeek()).isEqualTo(DayOfWeek.TUESDAY);
            assertThat(b.startTijd()).isEqualTo(LocalTime.of(9, 0));
            assertThat(b.eindTijd()).isEqualTo(LocalTime.of(12, 0));
            assertThat(b.duurInMinuten()).isEqualTo(45);
            assertThat(b.prijs()).isEqualTo(Bedrag.of("150.00"));
            assertThat(b.ingangsdatum()).isEqualTo(LocalDate.of(2027, 1, 1));
            assertThat(b.einddatum()).isEqualTo(LocalDate.of(2027, 12, 31));
        });
    }

    @Test
    void aanmaakPagina_staatPrijsInCentenToe() {
        long locatieId = locationAdministrationService.create(new CreateLocatieDto(
                "Testzaal", null, null, null, false));

        tester.startPage(BeschikbaarheidCreatePage.class, new PageParameters().add("locatieId", locatieId));

        assertThat(prijsVeld().getAttribute("step")).isEqualTo("0.01");
    }

    @Test
    void wijzigPagina_wijzigtCentenVanPrijs() {
        long locatieId = locationAdministrationService.create(new CreateLocatieDto(
                "Testzaal", null, null, null, false));
        locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(
                locatieId, CeremonieSoort.KLEIN, DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0), 45,
                Bedrag.of("100.50"), LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)));
        long id = locationAdministrationService.findBeschikbaarheden(locatieId).getFirst().id();
        tester.startPage(BeschikbaarheidUpdatePage.class,
                new PageParameters().add("locatieId", locatieId).add("id", id));
        assertThat(prijsVeld().getAttribute("step")).isEqualTo("0.01");

        FormTester form = formTester(FORM);
        form.setValue(veld(FORM, "prijs"), "100.30");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld(FORM, "opslaan"));

        tester.assertNoErrorMessage();
        assertThat(locationAdministrationService.findBeschikbaarheden(locatieId)).singleElement()
                .satisfies(b -> assertThat(b.prijs()).isEqualTo(Bedrag.of("100.30")));
    }

    private TagTester prijsVeld() {
        return TagTester.createTagByAttribute(tester.getLastResponseAsString(), "name", "prijs:input-container:control");
    }
}
