package nl.rotterdam.verbonden.core.features.location_administration.application;

import nl.rotterdam.verbonden.core.features.location_administration.domain.ChangeLocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateLocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.VrijeLocatieBestaatAlException;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Er is hooguit één vrije locatie: de migratie maakt hem aan en een unieke index bewaakt dat. Het beheer meldt een
 * tweede vrije locatie als fout, in plaats van de database de insert of update te laten weigeren.
 */
@VerbondenIntegrationTest
@Transactional
class VrijeLocatieBeheerIntegrationTest {

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Test
    void tweedeVrijeLocatieAanmaken_wordtGeweigerd() {
        assertThatThrownBy(() -> locationAdministrationService.create(locatie("Tweede vrije locatie", true)))
                .isInstanceOf(VrijeLocatieBestaatAlException.class);

        assertThat(locationAdministrationService.findAllLocaties())
                .filteredOn(ListLocatieDto::vrijeLocatie)
                .hasSize(1);
    }

    @Test
    void andereLocatieVrijMaken_wordtGeweigerd() {
        long zaalId = locationAdministrationService.create(locatie("Zaal", false));

        assertThatThrownBy(() -> locationAdministrationService.update(wijziging(zaalId, "Zaal", true)))
                .isInstanceOf(VrijeLocatieBestaatAlException.class);

        assertThat(locationAdministrationService.findById(zaalId).orElseThrow().vrijeLocatie()).isFalse();
    }

    @Test
    void deVrijeLocatieZelfWijzigen_blijftMogelijk() {
        long vrijeLocatieId = vrijeLocatieId();

        locationAdministrationService.update(wijziging(vrijeLocatieId, "Eigen locatie", true));

        assertThat(locationAdministrationService.findById(vrijeLocatieId).orElseThrow().naam())
                .isEqualTo("Eigen locatie");
    }

    @Test
    void naHetUitzettenVanDeVrijeLocatie_kanEenAndereLocatieVrijWorden() {
        long vrijeLocatieId = vrijeLocatieId();
        locationAdministrationService.update(wijziging(vrijeLocatieId, "Was vrij", false));

        long nieuweVrijeLocatieId = locationAdministrationService.create(locatie("Nieuwe vrije locatie", true));

        assertThat(vrijeLocatieId()).isEqualTo(nieuweVrijeLocatieId);
    }

    private long vrijeLocatieId() {
        return locationAdministrationService.findAllLocaties().stream()
                .filter(ListLocatieDto::vrijeLocatie)
                .findFirst()
                .orElseThrow()
                .id();
    }

    private static CreateLocatieDto locatie(String naam, boolean vrijeLocatie) {
        return new CreateLocatieDto(naam, null, "Omschrijving", null, vrijeLocatie);
    }

    private static ChangeLocatieDto wijziging(long id, String naam, boolean vrijeLocatie) {
        return new ChangeLocatieDto(id, naam, null, "Omschrijving", null, vrijeLocatie);
    }
}
