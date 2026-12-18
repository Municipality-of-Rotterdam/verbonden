package nl.rotterdam.verbonden.core.features.dossier_import.domain;

/**
 * Een trouwlocatie uit beheer, zoals de import die in een rij herkent en in de template als keuze aanbiedt.
 */
public record BeheerLocatie(long id, String naam, boolean vrijeLocatie) {
}
