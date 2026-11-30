package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import java.util.List;
import java.util.UUID;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BabsKeuzeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BabsVoorkeurenDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.ChangeBabsVoorkeurenDto;

public interface BabsKeuzeService {
    List<BabsKeuzeDto> vindAlleBabsen();
    BabsVoorkeurenDto vindVoorkeuren(UUID dossierId);
    void wijzigAlsBurger(UUID dossierId, BurgerServiceNummer bsn, ChangeBabsVoorkeurenDto voorkeuren);
    void wijzigAlsMedewerker(UUID dossierId, ChangeBabsVoorkeurenDto voorkeuren);
    void wijsToe(UUID dossierId, Long babsId, boolean eigen, long verwachteVersie);
}
