package nl.rotterdam.verbonden.core.features.location_administration.ui;

import nl.rotterdam.verbonden.core.features.location_administration.domain.ChangeBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.domain.Bedrag;

import java.io.Serializable;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

public class BeschikbaarheidFormDto implements Serializable {

    private CeremonieSoort ceremonieSoort = CeremonieSoort.GROOT;
    private DayOfWeek dagVanDeWeek = DayOfWeek.MONDAY;
    private LocalTime startTijd = null;
    private LocalTime eindTijd = null;
    private int duurInMinuten = 30;
    private Bedrag prijs = Bedrag.ZERO;
    private LocalDate ingangsdatum;
    private LocalDate einddatum;

    public CeremonieSoort getCeremonieSoort() {
        return ceremonieSoort;
    }

    public void setCeremonieSoort(CeremonieSoort ceremonieSoort) {
        this.ceremonieSoort = ceremonieSoort;
    }

    public DayOfWeek getDagVanDeWeek() {
        return dagVanDeWeek;
    }

    public void setDagVanDeWeek(DayOfWeek dagVanDeWeek) {
        this.dagVanDeWeek = dagVanDeWeek;
    }

    public LocalTime getStartTijd() {
        return startTijd;
    }

    public void setStartTijd(LocalTime startTijd) {
        this.startTijd = startTijd;
    }

    public LocalTime getEindTijd() {
        return eindTijd;
    }

    public void setEindTijd(LocalTime eindTijd) {
        this.eindTijd = eindTijd;
    }

    public int getDuurInMinuten() {
        return duurInMinuten;
    }

    public void setDuurInMinuten(int duurInMinuten) {
        this.duurInMinuten = duurInMinuten;
    }

    public Bedrag getPrijs() {
        return prijs;
    }

    public void setPrijs(Bedrag prijs) {
        this.prijs = prijs;
    }

    public LocalDate getIngangsdatum() {
        return ingangsdatum;
    }

    public void setIngangsdatum(LocalDate ingangsdatum) {
        this.ingangsdatum = ingangsdatum;
    }

    public LocalDate getEinddatum() {
        return einddatum;
    }

    public void setEinddatum(LocalDate einddatum) {
        this.einddatum = einddatum;
    }

    /** Een nieuwe beschikbaarheid geldt standaard voor het hele jaar van {@code vandaag}. */
    public static BeschikbaarheidFormDto leeg(LocalDate vandaag) {
        BeschikbaarheidFormDto form = new BeschikbaarheidFormDto();
        form.setIngangsdatum(vandaag.withDayOfYear(1));
        form.setEinddatum(vandaag.withMonth(12).withDayOfMonth(31));
        return form;
    }

    public static BeschikbaarheidFormDto vanDto(ChangeBeschikbaarheidDto dto) {
        BeschikbaarheidFormDto form = new BeschikbaarheidFormDto();
        form.setCeremonieSoort(dto.ceremonieSoort());
        form.setDagVanDeWeek(dto.dagVanDeWeek());
        form.setStartTijd(dto.startTijd());
        form.setEindTijd(dto.eindTijd());
        form.setDuurInMinuten(dto.duurInMinuten());
        form.setPrijs(dto.prijs());
        form.setIngangsdatum(dto.ingangsdatum());
        form.setEinddatum(dto.einddatum());
        return form;
    }
}
