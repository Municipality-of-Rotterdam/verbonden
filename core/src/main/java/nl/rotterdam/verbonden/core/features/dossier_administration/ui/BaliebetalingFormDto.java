package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import org.apache.wicket.markup.html.form.upload.FileUpload;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class BaliebetalingFormDto implements Serializable {

    private boolean betaald;
    private List<FileUpload> betaalbewijs = new ArrayList<>();

    public boolean isBetaald() {
        return betaald;
    }

    public void setBetaald(boolean betaald) {
        this.betaald = betaald;
    }

    public List<FileUpload> getBetaalbewijs() {
        return betaalbewijs;
    }

    public void setBetaalbewijs(List<FileUpload> betaalbewijs) {
        this.betaalbewijs = betaalbewijs;
    }
}
