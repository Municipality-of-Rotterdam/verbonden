package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBijlageType;
import org.apache.wicket.markup.html.form.upload.FileUpload;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class BijlageFormDto implements Serializable {

    private List<FileUpload> bestanden = new ArrayList<>();
    private DossierBijlageType bijlageType;
    private BijlageOpmerking opmerking;

    public List<FileUpload> getBestanden() {
        return bestanden;
    }

    public void setBestanden(List<FileUpload> bestanden) {
        this.bestanden = bestanden;
    }

    public DossierBijlageType getBijlageType() {
        return bijlageType;
    }

    public void setBijlageType(DossierBijlageType bijlageType) {
        this.bijlageType = bijlageType;
    }

    public BijlageOpmerking getOpmerking() {
        return opmerking;
    }

    public void setOpmerking(BijlageOpmerking opmerking) {
        this.opmerking = opmerking;
    }
}
