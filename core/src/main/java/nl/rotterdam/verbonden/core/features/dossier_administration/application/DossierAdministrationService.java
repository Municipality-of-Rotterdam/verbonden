package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierOverzichtDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.AfspraakInVerledenException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BetaalmutatieNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BaliebetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BestandNietToegestaanException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeExtrasDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangePartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBalieDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBaliebetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.IndienenZonderBetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailVerzendingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerHeeftAlDossierException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerNietInBrpException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerToevoegenNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreatePartnerDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingLooptAlException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietWijzigbaarException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TrouwboekjeKeuzeDto;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Dossierbeheer door medewerkers. Anders dan de burger mag een medewerker een dossier in elke status wijzigen,
 * bijvoorbeeld wanneer het paar na het indienen nog iets aan het huwelijk wil veranderen.
 */
public interface DossierAdministrationService {

    /**
     * @param kanaal alleen dossiers van dit kanaal, of {@code null} voor alle kanalen
     */
    List<ListDossierDto> search(String zoekterm, AanmaakKanaal kanaal, Pageable pageable);

    long count(String zoekterm, AanmaakKanaal kanaal);

    /**
     * Alle dossiers met alleen hun UUID, aanmaak- en indieningsmoment en status, nieuwste eerst. Bevat geen
     * persoonsgegevens en raadpleegt de BRP niet.
     */
    List<DossierOverzichtDto> findOverzicht();

    /**
     * Alle gegevens van een dossier. Legt in het inzagelog vast dat de ingelogde medewerker het dossier heeft
     * bekeken (AVG).
     *
     * @throws IllegalArgumentException wanneer het dossier niet bestaat
     */
    DossierDetailDto findDetail(UUID dossierId);

    /**
     * Hoeveel het paar meer heeft betaald dan het dossier nu kost, na verrekening met de open betaalmutaties;
     * hetzelfde bedrag als {@link DossierDetailDto#teVeelBetaald()}, maar zonder de inzage vast te leggen. Zo kan een
     * beheerpagina na een wijziging zien of het paar daardoor te veel heeft betaald.
     *
     * @return leeg als er niet te veel betaald is, of als het dossier geen afspraak heeft: dan staat de prijs nog
     *         niet vast
     * @throws IllegalArgumentException wanneer het dossier niet bestaat
     */
    Optional<Bedrag> findTeVeelBetaald(UUID dossierId);

    /**
     * Maakt een dossier aan voor twee partners die aan de balie of in een videogesprek aanwezig zijn. Beide
     * partners worden direct aan het dossier gekoppeld; de ingelogde medewerker wordt vastgelegd als degene
     * die hun identiteit heeft gecontroleerd. De partner(s) met BSN kunnen daarna zelf online verder.
     *
     * @return het id van het nieuwe dossier
     * @throws PartnerNietInBrpException      wanneer bij een BSN geen persoon in de BRP staat
     * @throws PartnerHeeftAlDossierException wanneer een partner al in een dossier staat
     */
    UUID create(CreateBalieDossierDto dto);

    /**
     * Wijzigt de ceremonie. Een bestaande afspraak wordt op dezelfde datum en tijd opnieuw geboekt voor de nieuwe
     * ceremonie, zodat locatie en slottarief kloppen; wordt het daardoor duurder, dan komt het verschil in een
     * betaalmutatie.
     *
     * @return {@code false} als de afspraak is vervallen omdat er op die datum en tijd geen tijdslot voor de nieuwe
     * ceremonie vrij is; de medewerker moet dan een nieuwe datum en tijd kiezen
     */
    boolean updateCeremonie(UUID dossierId, ChangeCeremonieDto dto);

    void keurVrijeTrouwlocatieGoed(UUID dossierId);

    /**
     * De tijden waarop het huwelijk van dit dossier op {@code datum} nog kan plaatsvinden; leeg voor een datum vóór
     * vandaag. Vandaag telt mee, ook de tijden die al voorbij zijn.
     */
    List<LocalTime> findBeschikbareTijden(UUID dossierId, LocalDate datum);

    /**
     * Verzet het huwelijk naar een vrij tijdslot. Wordt het daardoor duurder, dan komt het verschil in een
     * betaalmutatie. Vandaag mag, ook een tijd die al voorbij is.
     *
     * @throws AfspraakInVerledenException wanneer {@code datum} vóór vandaag ligt
     * @throws IllegalStateException wanneer het tijdslot niet (meer) vrij is
     */
    void updateAfspraak(UUID dossierId, LocalDate datum, LocalTime startTijd);

    /**
     * Voegt partner 2 toe aan een dossier met één partner, bijvoorbeeld wanneer die geen DigiD heeft of ontbrak bij
     * de import. Wat al is ingevuld blijft staan; een openstaande uitnodiging vervalt.
     *
     * @return het id van de nieuwe partner
     * @throws PartnerNietInBrpException             wanneer bij het BSN geen persoon in de BRP staat
     * @throws PartnerHeeftAlDossierException        wanneer de partner al in een actief dossier staat
     * @throws PartnerToevoegenNietMogelijkException wanneer het dossier niet precies één partner heeft
     * @throws DossierNietWijzigbaarException        wanneer het dossier is afgerond
     */
    long createPartner(UUID dossierId, CreatePartnerDto dto);

    /**
     * Wijzigt de gekozen achternaam en contactgegevens van een partner, en voor een partner zonder BSN ook diens
     * persoonsnummer en persoonsgegevens.
     *
     * @throws org.springframework.dao.OptimisticLockingFailureException wanneer de contactgegevens intussen door
     *         iemand anders zijn gewijzigd
     */
    void updatePartner(UUID dossierId, ChangePartnerDto dto);

    /**
     * Vervangt de getuigen; getuigen waarvan niets is ingevuld worden weggelaten.
     */
    void updateGetuigen(UUID dossierId, List<ChangeGetuigeDto> getuigen);

    List<TrouwboekjeKeuzeDto> findTrouwboekjes();

    void updateExtras(UUID dossierId, ChangeExtrasDto dto);

    /**
     * Of de gekozen datum en tijd niet meer kunnen. Het paar kan de aanvraag dan niet zelf indienen; een medewerker
     * wel, want die kan bewust van de planning afwijken.
     */
    boolean isTijdslotVervallen(UUID dossierId);

    /**
     * Dient een (aan de balie aangemaakt) dossier in dat niets kost, zodat het behandeld kan worden. Kost het
     * dossier geld, dan dient het in via de betaling: online, of met {@link #createBaliebetaling(UUID, Bedrag, CreateBaliebetalingDto)}.
     *
     * @throws DossierNietWijzigbaarException wanneer het dossier niet de status {@link DossierStatus#CONCEPT} heeft
     * @throws IndienenZonderBetalingNietMogelijkException wanneer het dossier geld kost
     * @throws nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietCompleetException
     *         wanneer nog niet alles is ingevuld
     */
    void dienIn(UUID dossierId);

    /**
     * Dient een geïmporteerd concept in. Een geïmporteerd dossier geldt als betaald: het mag ook als het geld kost.
     *
     * @param bevestigingsmail of het paar een bevestigingsmail krijgt
     * @throws IllegalArgumentException       wanneer het dossier niet is geïmporteerd
     * @throws DossierNietWijzigbaarException wanneer het dossier niet de status {@link DossierStatus#CONCEPT} heeft
     * @throws BetalingLooptAlException       wanneer er een online betaling voor de aanvraag loopt
     * @throws nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietCompleetException
     *         wanneer nog niet alles is ingevuld
     */
    void dienImportIn(UUID dossierId, boolean bevestigingsmail);

    /**
     * Annuleert een actief dossier, bijvoorbeeld omdat het paar afziet van het huwelijk. Alleen de backoffice kan
     * een dossier annuleren. Het dossier blijft bewaard, maar de partners kunnen daarna een nieuw dossier aanmaken
     * en het gereserveerde tijdslot komt vrij.
     *
     * @throws DossierNietWijzigbaarException wanneer het dossier geen status uit {@link DossierStatus#ACTIEVE_STATUSSEN} heeft
     */
    void annuleer(UUID dossierId);

    /**
     * Voegt een bestand toe aan het dossier, namens de ingelogde medewerker.
     *
     * @return het id van het bestand
     * @throws BestandNietToegestaanException wanneer het soort bestand niet is toegestaan, de inhoud niet bij de
     *                                        extensie past, of het bestand te groot is
     * @throws IllegalArgumentException wanneer het type bijlage ontbreekt
     */
    long createBestand(UUID dossierId, CreateDossierBestandDto dto);

    /**
     * Een bestand van het dossier, met inhoud. Legt in het inzagelog vast dat de ingelogde medewerker het
     * bestand heeft gedownload (AVG).
     *
     * @throws IllegalArgumentException wanneer het bestand niet bij dit dossier hoort
     */
    DossierBestandDto findBestand(UUID dossierId, long bestandId);

    /**
     * Verwijdert een bestand van het dossier.
     *
     * @throws BestandNietToegestaanException wanneer het bestand een betaalbewijs is: dat blijft bewaard
     */
    void deleteBestand(UUID dossierId, long bestandId);

    /**
     * Voegt een onveranderlijke notitie toe namens de ingelogde medewerker.
     *
     * @throws IllegalArgumentException wanneer de notitie leeg is of meer dan {@link CreateDossierNotitieDto#MAX_LENGTE} tekens bevat
     */
    long createNotitie(UUID dossierId, CreateDossierNotitieDto dto);

    /**
     * De notities van het dossier, nieuwste eerst.
     *
     * @throws IllegalArgumentException wanneer het dossier niet bestaat
     */
    List<ListDossierNotitieDto> findNotities(UUID dossierId);

    /**
     * De e-mails die voor het dossier zijn verstuurd of nog worden verstuurd, de nieuwste eerst.
     *
     * @throws IllegalArgumentException wanneer het dossier niet bestaat
     */
    List<ListDossierMailDto> findMails(UUID dossierId);

    /**
     * Een e-mail van het dossier met inhoud en verzendpogingen. Legt in het inzagelog vast dat de ingelogde
     * medewerker de e-mail heeft bekeken (AVG).
     *
     * @throws IllegalArgumentException wanneer het dossier of de e-mail niet bestaat
     */
    DossierMailDto findMail(UUID dossierId, long mailId);

    /**
     * De verzendstatus en -pogingen van een e-mail, om een al geopende e-mail bij te werken. Legt geen inzage vast:
     * die is al vastgelegd bij {@link #findMail}, en de inhoud van de e-mail zit er niet in.
     *
     * @throws IllegalArgumentException wanneer het dossier of de e-mail niet bestaat
     */
    DossierMailVerzendingDto findMailVerzending(UUID dossierId, long mailId);

    /**
     * Voegt een bedrag toe dat het paar nog moet betalen. Bij een concept (ook als het niet compleet is) betaalt het
     * paar het mee met de aanvraag, na het indienen apart.
     *
     * @return het id van de nieuwe betaalmutatie
     * @throws BetaalmutatieNietMogelijkException wanneer er geen betaalmutatie bij kan
     *         (zie {@link DossierStatus#isBetaalmutatieToevoegenMogelijk}), er een betaling van de aanvraag loopt, of de gegevens niet kloppen
     */
    long createBetaalmutatie(UUID dossierId, CreateBetaalmutatieDto dto);

    /**
     * Verwijdert een betaalmutatie waarvoor nog geen betaling is gestart, ook niet die van de aanvraag.
     *
     * @throws BetaalmutatieNietMogelijkException wanneer er al een betaling voor is gestart
     */
    void deleteBetaalmutatie(UUID dossierId, long betaalmutatieId);

    /**
     * Legt vast dat het paar de aanvraag aan de balie heeft betaald, en dient het dossier in, net als na een
     * gelukte online betaling. Het betaalbewijs komt bij de bestanden van het dossier.
     *
     * @return het id van de betaling
     * @throws BaliebetalingNietMogelijkException wanneer het dossier geen concept is, niet compleet is, niets kost,
     *                                            er nog een online betaling loopt, of het bedrag niet meer
     *                                            {@code getoondBedrag} is: wat de medewerker zag en het paar betaalde
     * @throws BestandNietToegestaanException     wanneer het betaalbewijs geen pdf of afbeelding is, of te groot is
     */
    long createBaliebetaling(UUID dossierId, Bedrag getoondBedrag, CreateBaliebetalingDto dto);

    /**
     * Legt vast dat het paar een betaalmutatie aan de balie heeft betaald: wat er na verrekening met te veel betaald
     * nog van over was (zie {@link ListBetaalmutatieDto#teBetalen()}). Het betaalbewijs komt bij de bestanden van het
     * dossier.
     *
     * @return het id van de betaling
     * @throws BaliebetalingNietMogelijkException wanneer het dossier geen betaalmutaties kent, de mutatie al
     *                                            betaald of helemaal verrekend is, er nog een online betaling
     *                                            voor loopt, of het bedrag niet meer {@code getoondBedrag} is
     * @throws BestandNietToegestaanException     wanneer het betaalbewijs geen pdf of afbeelding is, of te groot is
     */
    long createBaliebetaling(UUID dossierId, long betaalmutatieId, Bedrag getoondBedrag, CreateBaliebetalingDto dto);
}
