package nl.rotterdam.verbonden.core.features.dossier_mail.domain;

public record HandmatigeMailBijlageDto(String bestandsnaam, String contentType, byte[] inhoud) {

    public HandmatigeMailBijlageDto {
        inhoud = inhoud == null ? null : inhoud.clone();
    }

    @Override
    public byte[] inhoud() {
        return inhoud == null ? null : inhoud.clone();
    }
}
