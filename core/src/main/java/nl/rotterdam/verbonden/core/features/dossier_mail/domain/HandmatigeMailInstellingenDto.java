package nl.rotterdam.verbonden.core.features.dossier_mail.domain;

/**
 * Instellingen voor een e-mail die een medewerker opstelt.
 *
 * @param ondertekening      de ondertekening onder de standaardtekst
 * @param antwoordAdres      het adres waar de partners hun antwoord naartoe sturen, of {@code null} als dat niet is
 *                           ingesteld
 * @param maxBijlagenGrootte de grootte in bytes die de bijlagen samen mogen hebben
 */
public record HandmatigeMailInstellingenDto(String ondertekening, String antwoordAdres, long maxBijlagenGrootte) {
}
