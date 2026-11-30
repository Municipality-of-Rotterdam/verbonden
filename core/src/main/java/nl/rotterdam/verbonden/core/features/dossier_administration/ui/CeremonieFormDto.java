package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto;

import java.io.Serializable;
import java.util.List;

public class CeremonieFormDto implements Serializable {

    private RegistratieType registratieType;
    private ListMarriageTypeDto huwelijkstype;
    private CeremonieTaal taal;
    private Integer aantalBezoekers;

    public static CeremonieFormDto vanDto(DossierDetailDto dto, List<ListMarriageTypeDto> huwelijkstypen) {
        CeremonieFormDto form = new CeremonieFormDto();
        form.setRegistratieType(dto.registratieType());
        form.setHuwelijkstype(huwelijkstypen.stream().filter(t -> t.id() == dto.huwelijkstypeId())
                .findFirst().orElseThrow());
        form.setTaal(dto.taal());
        form.setAantalBezoekers(dto.aantalBezoekers());
        return form;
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
}
