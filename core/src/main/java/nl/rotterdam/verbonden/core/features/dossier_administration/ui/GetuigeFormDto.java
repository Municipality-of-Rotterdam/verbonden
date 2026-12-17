package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.PersonFullName;
import nl.rotterdam.verbonden.core.domain.PersonFullNameInvalidException;
import nl.rotterdam.verbonden.core.domain.PersonFullNameTooLongException;
import nl.rotterdam.verbonden.core.domain.PersonFullNameTooShortException;
import nl.rotterdam.verbonden.core.domain.Postcode;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto;

import java.io.Serializable;
import java.time.LocalDate;

public class GetuigeFormDto implements Serializable {

    private final int volgnummer;
    private PersonFullName naam;
    private String voornamen;
    private String achternaam;
    private LocalDate geboortedatum;
    private Postcode postcode;
    private String woonplaats;
    private String land = ChangeGetuigeDto.NEDERLAND;
    private BurgerServiceNummer bsn;

    public GetuigeFormDto(int volgnummer) {
        this.volgnummer = volgnummer;
    }

    public static GetuigeFormDto vanDto(DetailGetuigeDto dto) {
        GetuigeFormDto form = new GetuigeFormDto(dto.volgnummer());
        form.setNaam(naarPersonFullName(dto.naam()));
        form.setVoornamen(dto.voornamen());
        form.setAchternaam(dto.achternaam());
        form.setGeboortedatum(dto.geboortedatum());
        form.setPostcode(dto.postcode());
        form.setWoonplaats(dto.woonplaats());
        form.setBsn(dto.bsn());
        if (dto.land() != null) {
            form.setLand(dto.land());
        }
        return form;
    }

    /**
     * Een opgeslagen naam die niet aan de regels van {@link PersonFullName} voldoet (bijvoorbeeld uit een import),
     * laat het veld leeg, net als op het getuigenscherm van de burger.
     */
    private static PersonFullName naarPersonFullName(String naam) {
        if (naam == null || naam.isBlank()) {
            return null;
        }
        try {
            return new PersonFullName(naam);
        } catch (PersonFullNameInvalidException | PersonFullNameTooShortException | PersonFullNameTooLongException e) {
            return null;
        }
    }

    public ChangeGetuigeDto naarDto() {
        return new ChangeGetuigeDto(volgnummer, naam == null ? null : naam.getValue(), voornamen, achternaam, geboortedatum, postcode, woonplaats,
                land, bsn);
    }

    public int getVolgnummer() {
        return volgnummer;
    }

    public PersonFullName getNaam() {
        return naam;
    }

    public void setNaam(PersonFullName naam) {
        this.naam = naam;
    }

    public String getVoornamen() {
        return voornamen;
    }

    public void setVoornamen(String voornamen) {
        this.voornamen = voornamen;
    }

    public String getAchternaam() {
        return achternaam;
    }

    public void setAchternaam(String achternaam) {
        this.achternaam = achternaam;
    }

    public LocalDate getGeboortedatum() {
        return geboortedatum;
    }

    public void setGeboortedatum(LocalDate geboortedatum) {
        this.geboortedatum = geboortedatum;
    }

    public Postcode getPostcode() {
        return postcode;
    }

    public void setPostcode(Postcode postcode) {
        this.postcode = postcode;
    }

    public String getWoonplaats() {
        return woonplaats;
    }

    public void setWoonplaats(String woonplaats) {
        this.woonplaats = woonplaats;
    }

    public String getLand() {
        return land;
    }

    public void setLand(String land) {
        this.land = land;
    }

    public BurgerServiceNummer getBsn() {
        return bsn;
    }

    public void setBsn(BurgerServiceNummer bsn) {
        this.bsn = bsn;
    }
}
