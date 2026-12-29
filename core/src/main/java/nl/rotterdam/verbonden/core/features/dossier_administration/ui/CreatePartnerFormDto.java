package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreatePartnerDto;

import java.io.Serializable;

public class CreatePartnerFormDto implements Serializable {

    private boolean zonderBsn;
    private BurgerServiceNummer bsn;
    private final PersoonsgegevensFormDto persoonsgegevens = new PersoonsgegevensFormDto();
    private Telefoonnummer telefoonnummer;
    private Emailadres emailadres;
    private boolean identiteitGecontroleerd;

    public CreatePartnerDto naarDto() {
        return new CreatePartnerDto(
                zonderBsn ? null : bsn,
                zonderBsn ? persoonsgegevens.getPersoonsnummer() : null,
                zonderBsn ? persoonsgegevens.naarDto() : null,
                telefoonnummer,
                emailadres,
                identiteitGecontroleerd);
    }

    public boolean isZonderBsn() {
        return zonderBsn;
    }

    public void setZonderBsn(boolean zonderBsn) {
        this.zonderBsn = zonderBsn;
    }

    public BurgerServiceNummer getBsn() {
        return bsn;
    }

    public void setBsn(BurgerServiceNummer bsn) {
        this.bsn = bsn;
    }

    /** Alleen van belang voor een partner zonder BSN. */
    public PersoonsgegevensFormDto getPersoonsgegevens() {
        return persoonsgegevens;
    }

    public Telefoonnummer getTelefoonnummer() {
        return telefoonnummer;
    }

    public void setTelefoonnummer(Telefoonnummer telefoonnummer) {
        this.telefoonnummer = telefoonnummer;
    }

    public Emailadres getEmailadres() {
        return emailadres;
    }

    public void setEmailadres(Emailadres emailadres) {
        this.emailadres = emailadres;
    }

    public boolean isIdentiteitGecontroleerd() {
        return identiteitGecontroleerd;
    }

    public void setIdentiteitGecontroleerd(boolean identiteitGecontroleerd) {
        this.identiteitGecontroleerd = identiteitGecontroleerd;
    }
}
