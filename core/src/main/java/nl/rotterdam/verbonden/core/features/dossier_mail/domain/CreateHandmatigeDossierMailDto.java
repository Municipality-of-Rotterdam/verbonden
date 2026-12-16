package nl.rotterdam.verbonden.core.features.dossier_mail.domain;

import java.util.List;

public record CreateHandmatigeDossierMailDto(String onderwerp, String inhoud, List<HandmatigeMailBijlageDto> bijlagen,
                                             List<String> ontvangers) {

    public CreateHandmatigeDossierMailDto {
        bijlagen = bijlagen == null ? List.of() : List.copyOf(bijlagen);
        ontvangers = ontvangers == null ? List.of() : List.copyOf(ontvangers);
    }
}
