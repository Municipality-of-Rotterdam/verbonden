package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.features.marriage_intake.repository.DossiernummerTellerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
class DossiernummerServiceImpl implements DossiernummerService {

    /**
     * Vaste afkortingen: {@code Locale("nl")} geeft bijvoorbeeld {@code mrt.} met een punt.
     */
    private static final List<String> MAANDEN =
            List.of("jan", "feb", "mrt", "apr", "mei", "jun", "jul", "aug", "sep", "okt", "nov", "dec");

    private final DossiernummerTellerRepository tellerRepository;

    DossiernummerServiceImpl(DossiernummerTellerRepository tellerRepository) {
        this.tellerRepository = tellerRepository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public String volgendDossiernummer(LocalDate aanmaakdatum) {
        String jaarMaand = "%04d-%02d".formatted(aanmaakdatum.getYear(), aanmaakdatum.getMonthValue());
        tellerRepository.maakAanAlsNieuw(jaarMaand);
        int volgnummer = tellerRepository.findForUpdate(jaarMaand).volgendVolgnummer();
        return "vb-" + aanmaakdatum.getYear() + "-" + MAANDEN.get(aanmaakdatum.getMonthValue() - 1) + "-" + volgnummer;
    }
}
