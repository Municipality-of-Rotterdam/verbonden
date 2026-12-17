package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.TestPersonLookupService;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_2;
import static org.assertj.core.api.Assertions.assertThat;

@VerbondenIntegrationTest
@Transactional
class DossierslijstBrpNaamIntegrationTest {

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private PartnerBrpNaamService partnerBrpNaamService;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private TestPersonLookupService personLookupService;

    @AfterEach
    void brpWeerBereikbaar() {
        personLookupService.setOnbereikbaar(false);
    }

    @Test
    void search_toontPartnernamenZonderDeBrpTeBevragen() {
        UUID dossierId = testData.maakCompleetDossier();
        int lookupsPartner1 = lookups(BSN_PARTNER_1.getValue());
        int lookupsPartner2 = lookups(BSN_PARTNER_2.getValue());

        ListDossierDto dossier = zoek(dossierId);

        assertThat(dossier.naamPartner1()).isEqualTo("Pieter Jansen");
        assertThat(dossier.naamPartner2()).isEqualTo("Chavéliën Dëhlano");
        assertThat(lookups(BSN_PARTNER_1.getValue())).isEqualTo(lookupsPartner1);
        assertThat(lookups(BSN_PARTNER_2.getValue())).isEqualTo(lookupsPartner2);
    }

    @Test
    void dossierAanmakenLuktOokAlsDeBrpOnbereikbaarIs_enDeLijstZoektDeNaamDanZelfOp() {
        personLookupService.setOnbereikbaar(true);
        UUID dossierId = testData.maakConceptDossier();
        personLookupService.setOnbereikbaar(false);
        int lookups = lookups(BSN_PARTNER_1.getValue());

        assertThat(zoek(dossierId).naamPartner1()).isEqualTo("Pieter Jansen");
        assertThat(lookups(BSN_PARTNER_1.getValue())).isEqualTo(lookups + 1);
    }

    @Test
    void vulOntbrekendeNamenAan_legtDeNaamVast_zodatDeLijstDeBrpNietMeerBevraagt() {
        personLookupService.setOnbereikbaar(true);
        UUID dossierId = testData.maakConceptDossier();
        personLookupService.setOnbereikbaar(false);

        assertThat(partnerBrpNaamService.vulOntbrekendeNamenAan()).isPositive();

        int lookups = lookups(BSN_PARTNER_1.getValue());
        assertThat(zoek(dossierId).naamPartner1()).isEqualTo("Pieter Jansen");
        assertThat(lookups(BSN_PARTNER_1.getValue())).isEqualTo(lookups);
    }

    @Test
    void vulOntbrekendeNamenAan_slaatEenPartnerOverAlsDeBrpOnbereikbaarIs() {
        personLookupService.setOnbereikbaar(true);
        testData.maakConceptDossier();

        assertThat(partnerBrpNaamService.vulOntbrekendeNamenAan()).isZero();
    }

    private ListDossierDto zoek(UUID dossierId) {
        return dossierAdministrationService.search(dossierId.toString(), null, PageRequest.of(0, 10)).getFirst();
    }

    private int lookups(String bsn) {
        return personLookupService.getLookupCount(bsn);
    }
}
