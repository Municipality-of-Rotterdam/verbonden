package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import java.io.Serializable;

public class DossierMailFormDto implements Serializable {

    private String onderwerp;
    private String inhoud;
    private String ontvangers;

    public String getOnderwerp() {
        return onderwerp;
    }

    public void setOnderwerp(String onderwerp) {
        this.onderwerp = onderwerp;
    }

    public String getInhoud() {
        return inhoud;
    }

    public void setInhoud(String inhoud) {
        this.inhoud = inhoud;
    }

    public String getOntvangers() {
        return ontvangers;
    }

    public void setOntvangers(String ontvangers) {
        this.ontvangers = ontvangers;
    }
}
