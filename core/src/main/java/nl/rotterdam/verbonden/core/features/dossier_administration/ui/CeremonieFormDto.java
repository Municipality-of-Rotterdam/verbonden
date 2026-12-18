package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveVrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto;

import java.io.Serializable;
import java.util.List;

public class CeremonieFormDto implements Serializable {

    private RegistratieType registratieType;
    private ListMarriageTypeDto huwelijkstype;
    private CeremonieTaal taal;
    private Integer aantalBezoekers;
    private ListLocatieDto locatie;
    private String vrijeLocatieNaam;
    private String vrijeLocatieAdres;
    private Telefoonnummer vrijeLocatieTelefoonnummer;
    private String vrijeLocatieContactpersoon;

    public static CeremonieFormDto leeg() {
        CeremonieFormDto form = new CeremonieFormDto();
        form.setRegistratieType(RegistratieType.HUWELIJK);
        return form;
    }

    public static CeremonieFormDto vanDto(DossierDetailDto dto, List<ListMarriageTypeDto> huwelijkstypen,
                                          List<ListLocatieDto> alleLocaties) {
        CeremonieFormDto form = new CeremonieFormDto();
        form.setRegistratieType(dto.registratieType());
        form.setHuwelijkstype(huwelijkstypen.stream().filter(t -> t.id() == dto.huwelijkstypeId())
                .findFirst().orElseThrow());
        form.setTaal(dto.taal());
        form.setAantalBezoekers(dto.aantalBezoekers());
        form.setLocatie(alleLocaties.stream()
                .filter(locatie -> Long.valueOf(locatie.id()).equals(dto.locatieId()))
                .findFirst().orElse(null));
        if (dto.vrijeTrouwlocatie() != null) {
            form.setVrijeLocatieNaam(dto.vrijeTrouwlocatie().naam());
            form.setVrijeLocatieAdres(dto.vrijeTrouwlocatie().adres());
            form.setVrijeLocatieTelefoonnummer(dto.vrijeTrouwlocatie().telefoonnummer());
            form.setVrijeLocatieContactpersoon(dto.vrijeTrouwlocatie().contactpersoon());
        }
        return form;
    }

    SaveVrijeTrouwlocatieDto naarVrijeTrouwlocatieDto() {
        if (!isGroot() || locatie == null || !locatie.vrijeLocatie()) {
            return null;
        }
        return new SaveVrijeTrouwlocatieDto(vrijeLocatieNaam, vrijeLocatieAdres, vrijeLocatieTelefoonnummer,
                vrijeLocatieContactpersoon);
    }

    /** Bij een grote ceremonie kiest de medewerker zelf een trouwlocatie. */
    boolean isGroot() {
        return huwelijkstype != null && huwelijkstype.soort() == CeremonieSoort.GROOT;
    }

    Long getLocatieId() {
        return isGroot() && locatie != null ? locatie.id() : null;
    }

    int getAantalBezoekersVoorOpslaan() {
        if (huwelijkstype != null && huwelijkstype.soort() == CeremonieSoort.KLEIN) {
            return huwelijkstype.soort().getMinAantalBezoekers() + (taal == CeremonieTaal.ANDERS ? 1 : 0);
        }
        return aantalBezoekers;
    }

    public RegistratieType getRegistratieType() {
        return registratieType;
    }

    public void setRegistratieType(RegistratieType registratieType) {
        this.registratieType = registratieType;
    }

    public ListMarriageTypeDto getHuwelijkstype() {
        return huwelijkstype;
    }

    public void setHuwelijkstype(ListMarriageTypeDto huwelijkstype) {
        this.huwelijkstype = huwelijkstype;
    }

    public CeremonieTaal getTaal() {
        return taal;
    }

    public void setTaal(CeremonieTaal taal) {
        this.taal = taal;
    }

    public Integer getAantalBezoekers() {
        return aantalBezoekers;
    }

    public void setAantalBezoekers(Integer aantalBezoekers) {
        this.aantalBezoekers = aantalBezoekers;
    }

    public ListLocatieDto getLocatie() {
        return locatie;
    }

    public void setLocatie(ListLocatieDto locatie) {
        this.locatie = locatie;
    }

    public String getVrijeLocatieNaam() {
        return vrijeLocatieNaam;
    }

    public void setVrijeLocatieNaam(String vrijeLocatieNaam) {
        this.vrijeLocatieNaam = vrijeLocatieNaam;
    }

    public String getVrijeLocatieAdres() {
        return vrijeLocatieAdres;
    }

    public void setVrijeLocatieAdres(String vrijeLocatieAdres) {
        this.vrijeLocatieAdres = vrijeLocatieAdres;
    }

    public Telefoonnummer getVrijeLocatieTelefoonnummer() {
        return vrijeLocatieTelefoonnummer;
    }

    public void setVrijeLocatieTelefoonnummer(Telefoonnummer vrijeLocatieTelefoonnummer) {
        this.vrijeLocatieTelefoonnummer = vrijeLocatieTelefoonnummer;
    }

    public String getVrijeLocatieContactpersoon() {
        return vrijeLocatieContactpersoon;
    }

    public void setVrijeLocatieContactpersoon(String vrijeLocatieContactpersoon) {
        this.vrijeLocatieContactpersoon = vrijeLocatieContactpersoon;
    }
}
