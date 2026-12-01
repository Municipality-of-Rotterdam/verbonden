package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BabsKeuzeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BabsVoorkeurenDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.ChangeBabsVoorkeurenDto;

public class BabsFormDto implements Serializable {
    private Boolean eigen;
    private BabsKeuzeDto eerste;
    private BabsKeuzeDto tweede;
    private BabsKeuzeDto derde;
    private long versie;

    public static BabsFormDto vanDto(BabsVoorkeurenDto dto) {
        BabsFormDto f = new BabsFormDto();
        f.setEigen(dto.eigen());
        f.setVersie(dto.versie());
        if (dto.voorkeuren().size() > 0) f.setEerste(dto.voorkeuren().get(0));
        if (dto.voorkeuren().size() > 1) f.setTweede(dto.voorkeuren().get(1));
        if (dto.voorkeuren().size() > 2) f.setDerde(dto.voorkeuren().get(2));
        return f;
    }

    public ChangeBabsVoorkeurenDto naarDto() {
        List<Long> ids = new ArrayList<>();
        if (!Boolean.TRUE.equals(eigen)) {
            if (eerste != null) ids.add(eerste.id());
            if (tweede != null) ids.add(tweede.id());
            if (derde != null) ids.add(derde.id());
        }
        return new ChangeBabsVoorkeurenDto(eigen, ids, versie);
    }

    public Boolean getEigen() { return eigen; }
    public void setEigen(Boolean eigen) { this.eigen = eigen; }
    public BabsKeuzeDto getEerste() { return eerste; }
    public void setEerste(BabsKeuzeDto eerste) { this.eerste = eerste; }
    public BabsKeuzeDto getTweede() { return tweede; }
    public void setTweede(BabsKeuzeDto tweede) { this.tweede = tweede; }
    public BabsKeuzeDto getDerde() { return derde; }
    public void setDerde(BabsKeuzeDto derde) { this.derde = derde; }
    public long getVersie() { return versie; }
    public void setVersie(long versie) { this.versie = versie; }
}
