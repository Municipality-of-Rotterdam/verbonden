package nl.rotterdam.verbonden.core.features.dossier_administration.application;

/**
 * Houdt de naam uit de BRP bij die de dossierslijst toont, zodat die lijst de BRP niet per rij hoeft te bevragen.
 */
public interface PartnerBrpNaamService {

    /**
     * Legt de naam uit de BRP vast voor elke partner met BSN van wie die nog ontbreekt: partners van dossiers van
     * vóór het vastleggen, en partners bij wie de BRP bij het koppelen geen naam gaf. Een partner bij wie het
     * opzoeken mislukt, houdt de overige niet tegen; die komt bij een volgende aanroep opnieuw aan de beurt.
     *
     * @return het aantal partners van wie de naam is vastgelegd
     */
    int vulOntbrekendeNamenAan();
}
