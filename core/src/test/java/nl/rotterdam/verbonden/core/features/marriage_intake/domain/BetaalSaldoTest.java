package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BetaalSaldoTest {

    private static final Bedrag AVONDTARIEF_BETAALD = Bedrag.of("2209.10");
    private static final Bedrag OVERDAG = Bedrag.of("1124.80");
    private static final Bedrag TROUWBOEKJE = Bedrag.of("25.60");

    @Test
    void teVeelBetaald_dektDeOpenMutatie_nietsTeBetalenEnDeRestIsTeVeelBetaald() {
        BetaalSaldo saldo = BetaalSaldo.bereken(OVERDAG, true, AVONDTARIEF_BETAALD,
                List.of(handmatig(1, TROUWBOEKJE)));

        assertThat(saldo.teBetalen(1)).isEqualTo(Bedrag.ZERO);
        assertThat(saldo.verrekend(1)).isEqualTo(TROUWBOEKJE);
        // 2.209,10 betaald − (1.124,80 + 25,60) = 1.058,70; niet 1.084,30
        assertThat(saldo.teVeelBetaald()).contains(Bedrag.of("1058.70"));
    }

    @Test
    void teVeelBetaald_dektDeMutatieDeels_alleenHetRestantIsTeBetalen() {
        BetaalSaldo saldo = BetaalSaldo.bereken(Bedrag.of("100.00"), true, Bedrag.of("110.00"),
                List.of(handmatig(1, TROUWBOEKJE)));

        assertThat(saldo.verrekend(1)).isEqualTo(Bedrag.of("10.00"));
        assertThat(saldo.teBetalen(1)).isEqualTo(Bedrag.of("15.60"));
        assertThat(saldo.teVeelBetaald()).isEmpty();
    }

    @Test
    void nietsTeVeelBetaald_deHeleMutatieIsTeBetalen() {
        BetaalSaldo saldo = BetaalSaldo.bereken(Bedrag.of("100.00"), true, Bedrag.of("100.00"),
                List.of(handmatig(1, TROUWBOEKJE)));

        assertThat(saldo.verrekend(1)).isEqualTo(Bedrag.ZERO);
        assertThat(saldo.teBetalen(1)).isEqualTo(TROUWBOEKJE);
        assertThat(saldo.teVeelBetaald()).isEmpty();
        assertThat(saldo.overschot()).isEqualTo(Bedrag.ZERO);
    }

    @Test
    void deOudsteMutatieWordtEerstVerrekend() {
        BetaalSaldo saldo = BetaalSaldo.bereken(Bedrag.of("100.00"), true, Bedrag.of("130.00"),
                List.of(handmatig(1, Bedrag.of("20.00")), handmatig(2, Bedrag.of("20.00"))));

        assertThat(saldo.teBetalen(1)).isEqualTo(Bedrag.ZERO);
        assertThat(saldo.verrekend(2)).isEqualTo(Bedrag.of("10.00"));
        assertThat(saldo.teBetalen(2)).isEqualTo(Bedrag.of("10.00"));
    }

    @Test
    void eenPrijswijzigingZitAlInDeTotaalprijs() {
        // Betaald 100, daarna 17,80 duurder: de totaalprijs is 117,80 en de mutatie is het verschil
        BetaalSaldo saldo = BetaalSaldo.bereken(Bedrag.of("117.80"), true, Bedrag.of("100.00"),
                List.of(new BetaalSaldo.Mutatie(1, Bedrag.of("17.80"), true, false)));

        assertThat(saldo.teBetalen(1)).isEqualTo(Bedrag.of("17.80"));
        assertThat(saldo.teVeelBetaald()).isEmpty();
    }

    @Test
    void eenBetaaldeMutatieWordtNietVerrekendEnTeltMeeInWatBetaaldIs() {
        // Betaald: 100 voor de aanvraag en 15,60 voor het restant van de mutatie
        BetaalSaldo saldo = BetaalSaldo.bereken(Bedrag.of("100.00"), true, Bedrag.of("125.60"),
                List.of(new BetaalSaldo.Mutatie(1, TROUWBOEKJE, false, true)));

        assertThat(saldo.teBetalen(1)).isEqualTo(Bedrag.ZERO);
        assertThat(saldo.verrekend(1)).isEqualTo(Bedrag.ZERO);
        assertThat(saldo.teVeelBetaald()).isEmpty();
    }

    @Test
    void zonderAfspraak_geenTeVeelBetaald_maarWelVerrekend() {
        BetaalSaldo saldo = BetaalSaldo.bereken(Bedrag.ZERO, false, Bedrag.of("624.40"),
                List.of(handmatig(1, TROUWBOEKJE)));

        assertThat(saldo.teVeelBetaald()).isEmpty();
        assertThat(saldo.teBetalen(1)).isEqualTo(Bedrag.ZERO);
        assertThat(saldo.overschot()).isEqualTo(Bedrag.of("624.40"));
    }

    @Test
    void overschot_isWatBetaaldOfOpenIsBovenWatHetDossierKost() {
        BetaalSaldo saldo = BetaalSaldo.bereken(Bedrag.of("100.00"), true, Bedrag.of("130.00"),
                List.of(handmatig(1, Bedrag.of("20.00"))));

        assertThat(saldo.overschot()).isEqualTo(Bedrag.of("30.00"));
        assertThat(saldo.teVeelBetaald()).contains(Bedrag.of("10.00"));
    }

    private static BetaalSaldo.Mutatie handmatig(long id, Bedrag bedrag) {
        return new BetaalSaldo.Mutatie(id, bedrag, false, false);
    }
}
