package nl.rotterdam.verbonden.core.features.betaling_administration.application;

import nl.rotterdam.verbonden.core.features.betaling_administration.domain.BetalingWachtNietOpUitslagException;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

/**
 * Online betalingen inzien, en betalingen nalopen die op de uitslag van de betaalprovider wachten. Crediteren valt
 * buiten de applicatie.
 */
public interface BetalingAdministrationService {

    /**
     * Zoekt op (een deel van) het betalingskenmerk of het dossier-ID, of op het kenmerk bij de betaalprovider (bij
     * OBM het basket-id). Zo is een betaling die je bij OBM of de betaalprovider ziet, met het dossier erbij terug
     * te vinden. Een lege zoekterm (ook {@code null}) geeft alles. Nieuwste eerst.
     */
    Page<ListBetalingDto> search(String zoekterm, Pageable pageable);

    long count(String zoekterm);

    /** Alle betaalpogingen van een dossier, oudste eerst. */
    List<ListBetalingDto> findByDossierId(UUID dossierId);

    /**
     * Vraagt bij de betaalprovider de uitslag op van alle betalingen die langer dan
     * {@link nl.rotterdam.verbonden.core.config.OnlineBetalenConfig#getUitslagOpvragenNa()} op de uitslag wachten,
     * en verwerkt die net als een melding van de betaalprovider. Een fout bij één betaling wordt gelogd en houdt de
     * andere niet tegen.
     *
     * @return het aantal betalingen dat daarna niet meer op de uitslag wacht
     */
    int vraagWachtendeUitslagenOp();

    /**
     * Vraagt nu de uitslag op van één betaling, net als {@link #vraagWachtendeUitslagenOp()}. Wacht de betaling al
     * niet meer op de uitslag, dan wordt er niets opgevraagd.
     *
     * @return de stand daarna: {@link BetalingStatus#GESTART} als de betaalprovider nog geen uitslag kent
     * @throws IllegalArgumentException wanneer de betaling niet bij het dossier hoort
     * @throws nl.rotterdam.verbonden.core.online_betalen.OnlineBetalenNietBeschikbaarException
     *         wanneer de betaalprovider nu niet bereikbaar is
     */
    BetalingStatus vraagUitslagOp(UUID dossierId, String betalingskenmerk);

    /**
     * Legt namens de ingelogde medewerker de uitslag vast van een betaling die op de uitslag wacht, voor als de
     * betaalprovider die niet meldt en ook niet kent. Wordt verwerkt als een melding van de betaalprovider: na een
     * gelukte betaling van de aanvraag wordt het dossier ingediend.
     *
     * @throws IllegalArgumentException            wanneer de betaling niet bij het dossier hoort
     * @throws BetalingWachtNietOpUitslagException wanneer de betaling niet (meer) op de uitslag wacht
     */
    void legUitslagVast(UUID dossierId, String betalingskenmerk, BetaalUitslag uitslag);
}
