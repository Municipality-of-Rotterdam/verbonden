package nl.rotterdam.verbonden.core.identity;

import java.util.function.Supplier;

/**
 * Voert werk uit dat niet door een ingelogde gebruiker wordt gedaan, maar door Verbonden zelf: bijvoorbeeld bij het
 * opstarten of in een {@code @Scheduled}-verwerker. Zo'n taak draait buiten een request, dus zonder gebruiker in de
 * {@code SecurityContext}. Koppelingen die bijhouden wie iets opvraagt (zoals de BRP), weten dan niet namens wie het
 * gebeurt.
 *
 * <p>Wie een systeemtaak start, zegt dat hier expliciet, met een naam die de taak herkenbaar maakt in logs en
 * protocollering. Een koppeling hoeft dus niet te raden dat het om een systeemtaak gaat als er niemand is ingelogd.
 *
 * <p>De standaardimplementatie zet een {@code Authentication} met de naam van de taak in de {@code SecurityContext}.
 * Een adapter die een eigen soort gebruiker verwacht, biedt een eigen implementatie aan (met {@code @Primary}).
 */
public interface SysteemTaakUitvoerder {

    /**
     * Voert {@code werk} uit als systeemtaak {@code taak} en zet daarna de gebruiker van vóór de aanroep terug, ook
     * als het werk een exception gooit.
     *
     * @param taak herkenbare naam van de taak, bijvoorbeeld {@code brp-naam-aanvullen}
     */
    <T> T voerUitAlsSysteem(String taak, Supplier<T> werk);
}
