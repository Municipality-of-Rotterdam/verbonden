package nl.rotterdam.verbonden.core.features.dossier_mail.domain;

/**
 * Een bijlage van een handmatige e-mail. De inhoud wordt niet gekopieerd: bijlagen kunnen groot zijn, dus de
 * aanroeper wijzigt de array niet meer nadat hij hem heeft doorgegeven.
 */
public record HandmatigeMailBijlageDto(String bestandsnaam, String contentType, byte[] inhoud) {
}
