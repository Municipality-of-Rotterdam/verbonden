package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.identity.SysteemTaakUitvoerder;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

class PartnerBrpNaamAanvullerTest {

    @Test
    void vultDeNamenAanAlsSysteemtaak() {
        OnthoudendeUitvoerder uitvoerder = new OnthoudendeUitvoerder();
        List<String> aanvullenGebeurdTijdens = new ArrayList<>();
        PartnerBrpNaamService service = () -> {
            aanvullenGebeurdTijdens.add(uitvoerder.lopendeTaak);
            return 1;
        };

        new PartnerBrpNaamAanvuller(service, uitvoerder).vulAan();

        assertThat(aanvullenGebeurdTijdens).containsExactly(PartnerBrpNaamAanvuller.TAAK);
    }

    private static final class OnthoudendeUitvoerder implements SysteemTaakUitvoerder {

        private String lopendeTaak;

        @Override
        public <T> T voerUitAlsSysteem(String taak, Supplier<T> werk) {
            lopendeTaak = taak;
            try {
                return werk.get();
            } finally {
                lopendeTaak = null;
            }
        }
    }
}
