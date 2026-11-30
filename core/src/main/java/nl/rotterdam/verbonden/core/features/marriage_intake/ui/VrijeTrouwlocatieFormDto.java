package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveVrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.VrijeTrouwlocatieDto;

import java.io.Serializable;

/**
 * Formulier voor de gegevens van de locatie die het paar zelf kiest.
 */
public class VrijeTrouwlocatieFormDto implements Serializable {

    private String naam;
    private String adres;
    private Telefoonnummer telefoonnummer;
    private String contactpersoon;

    static VrijeTrouwlocatieFormDto vanDto(VrijeTrouwlocatieDto dto) {
        VrijeTrouwlocatieFormDto form = new VrijeTrouwlocatieFormDto();
        form.setNaam(dto.naam());
        form.setAdres(dto.adres());
        form.setTelefoonnummer(dto.telefoonnummer());
        form.setContactpersoon(dto.contactpersoon());
        return form;
    }

    SaveVrijeTrouwlocatieDto naarDto() {
        return new SaveVrijeTrouwlocatieDto(naam, adres, telefoonnummer, contactpersoon);
    }

    public String getNaam() {
        return naam;
    }

    public void setNaam(String naam) {
        this.naam = naam;
    }

    public String getAdres() {
        return adres;
    }

    public void setAdres(String adres) {
        this.adres = adres;
    }

    public Telefoonnummer getTelefoonnummer() {
        return telefoonnummer;
    }

    public void setTelefoonnummer(Telefoonnummer telefoonnummer) {
        this.telefoonnummer = telefoonnummer;
    }

    public String getContactpersoon() {
        return contactpersoon;
    }

    public void setContactpersoon(String contactpersoon) {
        this.contactpersoon = contactpersoon;
    }
}
