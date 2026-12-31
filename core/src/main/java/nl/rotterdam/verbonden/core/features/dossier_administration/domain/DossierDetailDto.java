package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.OntbrekendOnderdeel;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.VrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SidebarExtraItemDto;
import nl.rotterdam.verbonden.core.domain.Bedrag;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Alle gegevens van een dossier, voor de detailpagina in beheer.
 *
 * @param aangemaaktDoor de medewerker die het dossier aanmaakte, of {@code null} bij {@link AanmaakKanaal#ONLINE}
 * @param extras         de gekozen extra's met hun prijs, voor de weergave
 * @param extraKeuzes    dezelfde keuzes, als uitgangspunt om ze te wijzigen
 * @param totaalPrijs    wat de ceremonie, de locatie en de extra's nu kosten; automatische betaalmutaties
 *                       (prijswijziging) zitten hier al in
 * @param ontbrekendeOnderdelen wat nog ingevuld moet worden voordat het dossier ingediend kan worden; leeg als het
 *                       dossier compleet is
 * @param betalingen     alle betaalpogingen, online en aan de balie, oudste eerst
 * @param betaalmutaties bedragen die het paar moet betalen of heeft betaald, bij de aanvraag of na het indienen
 * @param handmatigeBetaalmutaties de som van de handmatige betaalmutaties, betaald of niet; die komen bovenop de
 *                       totaalprijs. {@link Bedrag#ZERO} als er geen zijn.
 * @param teVeelBetaald  hoeveel er meer betaald is dan het dossier nu kost, bijvoorbeeld na het schrappen van een
 *                       extra, na verrekening met de open betaalmutaties; {@code null} als dat niet zo is, of als er
 *                       geen afspraak is (dan staat de prijs nog niet vast). Terugbetalen gaat buiten Verbonden om.
 */
public record DossierDetailDto(
        UUID dossierId,
        String dossiernummer,
        DossierStatus status,
        AanmaakKanaal kanaal,
        String aangemaaktDoor,
        LocalDateTime aangemaaktOp,
        LocalDateTime ingediendOp,
        RegistratieType registratieType,
        long huwelijkstypeId,
        CeremonieSoort ceremonieSoort,
        CeremonieTaal taal,
        Integer aantalBezoekers,
        Long locatieId,
        String locatieNaam,
        VrijeTrouwlocatieDto vrijeTrouwlocatie,
        LocalDateTime datumTijdHuwelijk,
        Bedrag locatiePrijs,
        List<DetailPartnerDto> partners,
        List<DetailGetuigeDto> getuigen,
        List<SidebarExtraItemDto> extras,
        ChangeExtrasDto extraKeuzes,
        Bedrag totaalPrijs,
        List<OntbrekendOnderdeel> ontbrekendeOnderdelen,
        List<ListDossierBestandDto> bestanden,
        List<ListBetalingDto> betalingen,
        List<ListBetaalmutatieDto> betaalmutaties,
        Bedrag handmatigeBetaalmutaties,
        Bedrag teVeelBetaald
) implements Serializable {

    /**
     * Wat het dossier in totaal kost: de totaalprijs plus de handmatige betaalmutaties. Dit is het bedrag waartegen
     * {@link #teVeelBetaald()} wat er betaald is afzet; {@code null} zolang er geen totaalprijs is.
     */
    public Bedrag totaalMetBetaalmutaties() {
        if (!handmatigeBetaalmutaties.isPositive()) {
            return totaalPrijs;
        }
        return (totaalPrijs != null ? totaalPrijs : Bedrag.ZERO).plus(handmatigeBetaalmutaties);
    }

    /** Of een medewerker een betaalmutatie kan toevoegen. */
    public boolean betaalmutatieToevoegenMogelijk() {
        return status.isBetaalmutatieToevoegenMogelijk(kanaal);
    }

    /** Of alles is ingevuld wat nodig is om het dossier in te dienen. */
    public boolean compleet() {
        return ontbrekendeOnderdelen.isEmpty();
    }
}
