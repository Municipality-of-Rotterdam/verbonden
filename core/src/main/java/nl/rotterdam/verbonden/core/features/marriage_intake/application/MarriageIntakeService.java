package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.ChangeIntakeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierAccessOutcome;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TrouwboekjeKeuzeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveExtrasDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.GetuigeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveGetuigenDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveVrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.VrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BeschikbareLocatieDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface MarriageIntakeService {

    List<IntakeMarriageTypeDto> findAllMarriageTypes();

    List<PartnerGegevensDto> findPartnerGegevens(UUID dossierId);

    UUID create(CreateDossierDto dto);

    /**
     * Wijzigt het soort registratie en de ceremonie. Bij een andere ceremonie vervallen de datum, de getuigen, het
     * aantal bezoekers en de extra's: die vult de burger opnieuw in.
     */
    void updateIntake(UUID dossierId, ChangeIntakeDto dto);

    List<BeschikbareLocatieDto> findBeschikbareLocaties(UUID dossierId);

    void kiesLocatie(UUID dossierId, long locatieId);

    void slaVrijeTrouwlocatieOp(UUID dossierId, SaveVrijeTrouwlocatieDto dto);

    Optional<VrijeTrouwlocatieDto> findVrijeTrouwlocatie(UUID dossierId);

    /**
     * Legt de taal vast waarin de ceremonie plaatsvindt.
     */
    void slaTaalOp(UUID dossierId, CeremonieTaal taal);

    /**
     * Legt het aantal bezoekers vast.
     *
     * @throws IllegalArgumentException wanneer het aantal negatief is of boven het maximum van de ceremonie ligt
     */
    void slaAantalBezoekersOp(UUID dossierId, int aantalBezoekers);

    /**
     * Returns the UUID of the active dossier (see {@link DossierStatus#ACTIEVE_STATUSSEN}) in which the given BSN appears
     * as partner, or {@link Optional#empty()} when no such dossier exists. Rejected and cancelled dossiers are
     * kept for the retention period, but are not returned.
     */
    Optional<UUID> findDossierIdByBsn(BurgerServiceNummer bsn);

    /**
     * Determines access to a requested dossier for the given BSN. Never changes a dossier: joining
     * as second partner requires an explicit {@link #acceptInvitation}, so that merely opening a
     * dossier link (a GET) does not link anyone to a dossier.
     * Only active dossiers (see {@link DossierStatus#ACTIEVE_STATUSSEN}) count.
     * <ul>
     *   <li>If the requested dossier is the active dossier of bsn:
     *       returns {@link DossierAccessOutcome.Scenario#GRANTED} with the requested dossier ID.</li>
     *   <li>If the requested dossier is a concept without second partner, and bsn has no active dossier or only
     *       a concept in which it is the sole partner: returns {@link DossierAccessOutcome.Scenario#INVITED}
     *       with the requested dossier ID.</li>
     *   <li>If the requested dossier is such a concept, but the active dossier of bsn is submitted or has a
     *       second partner: returns {@link DossierAccessOutcome.Scenario#INVITATION_BLOCKED} with the ID of
     *       the dossier of bsn.</li>
     *   <li>Otherwise, if bsn has an active dossier:
     *       returns {@link DossierAccessOutcome.Scenario#SWITCHED_DOSSIER} with that dossier's ID.</li>
     *   <li>Otherwise: returns {@link DossierAccessOutcome.Scenario#NOT_AUTHORIZED} with a {@code null}
     *       dossier ID.</li>
     * </ul>
     */
    DossierAccessOutcome resolveAccess(UUID requestedDossierId, BurgerServiceNummer bsn);

    /**
     * Registers the BSN as second partner of the dossier, after the citizen explicitly accepted the
     * invitation. Re-checks the {@link DossierAccessOutcome.Scenario#INVITED} conditions, since the
     * dossier may have changed since the invitation was shown. A concept of the BSN itself is cancelled
     * ({@link DossierStatus#GEANNULEERD}): a BSN has at most one active dossier.
     * <p>
     * Accepting again when the BSN is already a partner of this dossier does nothing, so a second click on the
     * accept button (for example while the first request is still running) does not end in an error.
     *
     * @throws IllegalStateException when the BSN is not (or no longer) invited to this dossier
     */
    void acceptInvitation(UUID dossierId, BurgerServiceNummer bsn);

    DossierSamenvattingDto findByDossierId(UUID id);

    DossierStatus findStatus(UUID dossierId);

    /**
     * Legt de keuzes van het dossier definitief vast: het dossier krijgt de status
     * {@link DossierStatus#INGEDIEND} en kan daarna niet meer door de burger worden gewijzigd.
     *
     * @throws nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietWijzigbaarException
     *         wanneer het dossier geen {@link DossierStatus#CONCEPT} meer is
     * @throws nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietCompleetException
     *         wanneer nog niet alle keuzes en gegevens zijn ingevuld
     */
    void dienIn(UUID dossierId);

    /**
     * Of de gekozen datum en tijd niet meer kunnen; zie {@link AfspraakPlanningService#isTijdslotVervallen(UUID)}.
     */
    boolean isTijdslotVervallen(UUID dossierId);

    /**
     * Als {@link #dienIn}, maar het paar krijgt geen bevestigingsmail.
     */
    void dienInZonderBevestigingsmail(UUID dossierId);

    /**
     * Dient een dossier in na een gelukte betaling, ook als het intussen niet meer compleet is. Geeft {@code false}
     * terug als het dossier geen concept meer is, bijvoorbeeld omdat het intussen is ingediend of geannuleerd.
     */
    boolean dienInNaBetaling(UUID dossierId);

    /**
     * Geeft de prijs van de internationale huwelijksakte: de bij het indienen vastgelegde prijs, of — zolang
     * het dossier nog niet is ingediend — het tarief van vandaag.
     */
    Bedrag findInternationaleAktePrijs(UUID dossierId);

    Set<LocalDate> findBeschikbareDatums(UUID dossierId, YearMonth maand);

    List<LocalDateTime> findBeschikbareSlots(UUID dossierId, YearMonth maand);

    /**
     * Alle vrije tijdsloten voor het dossier, inclusief het tijdslot dat het dossier zelf al heeft geboekt.
     */
    Collection<LocalDateTime> findAllBeschikbareSlots(UUID dossierId);

    /**
     * Het geboekte tijdslot van het dossier, of {@code null} als er nog geen afspraak is.
     */
    LocalDateTime findDatumTijdHuwelijk(UUID dossierId);

    List<LocalTime> findBeschikbareTijden(UUID dossierId, LocalDate datum);

    void slaAfspraakOp(UUID dossierId, LocalDate datum, LocalTime startTijd);

    void verwijderAfspraak(UUID dossierId);

    List<GetuigeDto> findGetuigen(UUID dossierId);

    void slaGetuigenOp(UUID dossierId, List<SaveGetuigenDto> getuigen);

    void slaGetuigeOp(UUID dossierId, SaveGetuigenDto getuige);

    /**
     * Legt de gekozen achternaam vast van de partner met {@code volgorde} (1 of 2). Zodra beide partners
     * gekoppeld zijn, mag elke partner dit ook voor de ander doen.
     */
    void slaPartnerGegevensOp(UUID dossierId, int volgorde, String gekozenAchternaam);

    /**
     * Legt de contactgegevens vast van de partner met {@code volgorde} (1 of 2). Zodra beide partners gekoppeld
     * zijn, mag elke partner dit ook voor de ander doen; {@code versie} voorkomt dat ze daarbij elkaars
     * wijzigingen ongemerkt overschrijven.
     *
     * @param versie de {@link PartnerGegevensDto#versie()} waarop de wijziging is gebaseerd
     * @return de nieuwe versie, als basis voor een volgende wijziging
     * @throws org.springframework.dao.OptimisticLockingFailureException wanneer de contactgegevens
     *         intussen door iemand anders zijn gewijzigd
     */
    long slaContactGegevensOp(UUID dossierId, int volgorde, long versie,
                              Telefoonnummer telefoonnummer, Emailadres emailadres);

    void delete(UUID dossierId);

    List<TrouwboekjeKeuzeDto> findActieveTrouwboekjes();

    SaveExtrasDto findExtrasSelecties(UUID dossierId);

    void slaExtrasOp(UUID dossierId, SaveExtrasDto dto);

    /**
     * Legt vast dat de burger de stap Extra's heeft doorlopen. De stap telt daarna als afgerond, ook als er geen
     * extra's gekozen zijn.
     *
     * @throws nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietWijzigbaarException
     *         wanneer het dossier geen {@link DossierStatus#CONCEPT} meer is
     */
    void markeerExtrasDoorlopen(UUID dossierId);
}
