package nl.rotterdam.verbonden.core.features.betaling_administration.application;

import nl.rotterdam.verbonden.core.config.OnlineBetalenConfig;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.BetalingWachtNietOpUitslagException;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto;
import nl.rotterdam.verbonden.core.features.betaling_administration.repository.BetalingAdministrationRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagMelding;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagVerwerker;
import nl.rotterdam.verbonden.core.online_betalen.OnlineBetaalService;
import nl.rotterdam.verbonden.core.persistence.BetalingEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
class BetalingAdministrationServiceImpl implements BetalingAdministrationService {

    private static final Logger LOG = LoggerFactory.getLogger(BetalingAdministrationServiceImpl.class);

    private final BetalingAdministrationRepository repository;
    private final OnlineBetaalService onlineBetaalService;
    private final BetaalUitslagVerwerker betaalUitslagVerwerker;
    private final CurrentUserProvider currentUserProvider;
    private final OnlineBetalenConfig config;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

    BetalingAdministrationServiceImpl(BetalingAdministrationRepository repository,
                                      OnlineBetaalService onlineBetaalService,
                                      BetaalUitslagVerwerker betaalUitslagVerwerker,
                                      CurrentUserProvider currentUserProvider,
                                      OnlineBetalenConfig config,
                                      Clock clock,
                                      PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.onlineBetaalService = onlineBetaalService;
        this.betaalUitslagVerwerker = betaalUitslagVerwerker;
        this.currentUserProvider = currentUserProvider;
        this.config = config;
        this.clock = clock;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ListBetalingDto> search(String zoekterm, Pageable pageable) {
        return repository.search(schoon(zoekterm), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public long count(String zoekterm) {
        return repository.count(schoon(zoekterm));
    }

    /** Een leeg zoekveld komt uit Wicket als {@code null}. */
    private static String schoon(String zoekterm) {
        return zoekterm == null ? "" : zoekterm.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListBetalingDto> findByDossierId(UUID dossierId) {
        return repository.findByDossierId(dossierId);
    }

    /**
     * Zonder transactie: de betaalprovider wordt per betaling buiten een transactie aangeroepen, en elke uitslag
     * wordt in een eigen transactie verwerkt. Zo houdt een trage betaalprovider geen databaseverbinding vast en
     * rolt een fout bij één betaling de andere niet terug.
     */
    @Override
    public int vraagWachtendeUitslagenOp() {
        LocalDateTime wachtSinds = LocalDateTime.now(clock).minus(config.getUitslagOpvragenNa());
        List<String> kenmerken = Objects.requireNonNull(transactionTemplate.execute(status ->
                repository.findKenmerkenVanWachtendeBetalingen(BetalingStatus.GESTART, wachtSinds)));
        int afgerond = 0;
        for (String kenmerk : kenmerken) {
            try {
                if (vraagOpEnVerwerk(kenmerk) != BetalingStatus.GESTART) {
                    afgerond++;
                }
            } catch (RuntimeException e) {
                // Eén betaling die misgaat, mag de andere betalingen niet tegenhouden.
                LOG.error("Uitslag opvragen van betaling {} is mislukt", kenmerk, e);
            }
        }
        if (!kenmerken.isEmpty()) {
            LOG.info("Uitslag opgevraagd van {} betalingen die op de uitslag wachten; {} afgerond",
                    kenmerken.size(), afgerond);
        }
        return afgerond;
    }

    /** Zonder transactie, om dezelfde reden als {@link #vraagWachtendeUitslagenOp()}. */
    @Override
    public BetalingStatus vraagUitslagOp(UUID dossierId, String betalingskenmerk) {
        if (!repository.existsByBetalingskenmerkAndDossier_Uuid(betalingskenmerk, dossierId)) {
            throw new IllegalArgumentException("Betaling " + betalingskenmerk + " hoort niet bij dossier " + dossierId);
        }
        return vraagOpEnVerwerk(betalingskenmerk);
    }

    /**
     * Vraagt de uitslag op als de betaling er nog op wacht, en verwerkt hem net als een melding van de
     * betaalprovider.
     *
     * @return de stand daarna
     */
    private BetalingStatus vraagOpEnVerwerk(String betalingskenmerk) {
        Wachtend betaling = Objects.requireNonNull(transactionTemplate.execute(status -> repository
                .findByBetalingskenmerk(betalingskenmerk)
                .map(b -> new Wachtend(b.getStatus(), b.getExterneReferentie()))
                .orElseThrow()));
        if (betaling.status() != BetalingStatus.GESTART) {
            return betaling.status();
        }
        Optional<BetaalUitslagMelding> melding =
                onlineBetaalService.vraagUitslagOp(betalingskenmerk, betaling.externeReferentie());
        if (melding.isEmpty()) {
            LOG.info("Betaalprovider kent nog geen uitslag van betaling {}", betalingskenmerk);
            return BetalingStatus.GESTART;
        }
        if (!betalingskenmerk.equals(melding.get().betalingskenmerk())) {
            LOG.error("Uitslag voor betaling {} genegeerd: de betaalprovider gaf het kenmerk {}",
                    betalingskenmerk, melding.get().betalingskenmerk());
            return BetalingStatus.GESTART;
        }
        LOG.info("Betaalprovider meldt na opvragen uitslag {} van betaling {}", melding.get().uitslag(),
                betalingskenmerk);
        betaalUitslagVerwerker.verwerkUitslag(melding.get());
        return Objects.requireNonNull(transactionTemplate.execute(status -> repository
                .findByBetalingskenmerk(betalingskenmerk).orElseThrow().getStatus()));
    }

    @Override
    @Transactional
    public void legUitslagVast(UUID dossierId, String betalingskenmerk, BetaalUitslag uitslag) {
        BetalingEntity betaling = getBetaling(dossierId, betalingskenmerk);
        if (betaling.getStatus() != BetalingStatus.GESTART) {
            throw new BetalingWachtNietOpUitslagException("Betaling " + betalingskenmerk
                    + " wacht niet meer op de uitslag, maar is " + betaling.getStatus());
        }
        String medewerker = currentUserProvider.getCurrentUser().getUserId();
        betaling.setUitslagVastgelegdDoor(medewerker);
        // Dezelfde verwerking als een melding van de betaalprovider: na een gelukte betaling wordt het dossier
        // ingediend.
        betaalUitslagVerwerker.verwerkUitslag(new BetaalUitslagMelding(betalingskenmerk, null, null, uitslag));
        LOG.info("Uitslag {} van betaling {} voor dossier {} handmatig vastgelegd door {}", uitslag,
                betalingskenmerk, dossierId, medewerker);
    }

    /**
     * De betaling, vergrendeld tot het einde van de transactie, zodat een melding of opvraging die tegelijk binnenkomt
     * wacht en daarna ziet dat de uitslag er al is.
     */
    private BetalingEntity getBetaling(UUID dossierId, String betalingskenmerk) {
        return repository.findByBetalingskenmerkAndDossier_Uuid(betalingskenmerk, dossierId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Betaling " + betalingskenmerk + " hoort niet bij dossier " + dossierId));
    }

    private record Wachtend(BetalingStatus status, String externeReferentie) {
    }
}
