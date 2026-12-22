package nl.rotterdam.verbonden.core.features.dossier_import.domain;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;

/**
 * Een huwelijkstype uit beheer, zoals de import het in een rij herkent en in de template als keuze aanbiedt.
 */
public record BeheerHuwelijkstype(long id, String titel, CeremonieSoort soort, boolean active) {
}
