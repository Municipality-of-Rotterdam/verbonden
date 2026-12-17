package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;

/**
 * Een partner met BSN van wie de naam uit de BRP nog niet is vastgelegd.
 */
public record PartnerZonderBrpNaam(long partnerId, BurgerServiceNummer bsn) {
}
