package nl.rotterdam.verbonden.core.features.dossier_mail.domain;

import java.util.List;

/**
 * Een e-mail die een medewerker aan de partners stuurt.
 *
 * @param ontvangers de e-mailadressen van de partners zoals de medewerker ze zag bij het opstellen. De e-mail wordt
 *                   alleen verstuurd als de partners nog steeds precies deze adressen hebben.
 */
public record CreateHandmatigeDossierMailDto(String onderwerp, String inhoud, List<HandmatigeMailBijlageDto> bijlagen,
                                             List<String> ontvangers) {

    public CreateHandmatigeDossierMailDto {
        bijlagen = bijlagen == null ? List.of() : List.copyOf(bijlagen);
        ontvangers = ontvangers == null ? List.of() : List.copyOf(ontvangers);
    }
}
