package nl.rotterdam.verbonden.core.persistence;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetaalSaldo;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.online_betalen.BetaalSoort;
import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;
import nl.rotterdam.verbonden.core.domain.BuitenlandsPersoonsnummer;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveVrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "huwelijksdossiers")
@DynamicUpdate
public class HuwelijksDossierEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", nullable = false, unique = true, updatable = false)
    private UUID uuid;

    /**
     * Het leesbare nummer van het dossier, bijvoorbeeld {@code vb-2027-jan-12}. Een geïmporteerd dossier houdt het
     * nummer uit het systeem waar het vandaan komt.
     */
    @Column(name = "dossiernummer", nullable = false, unique = true, updatable = false, length = 50)
    private String dossiernummer;

    @PrePersist
    private void generateUuid() {
        if (uuid == null) {
            uuid = UUID.randomUUID();
        }
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "registratie_type", nullable = false)
    private RegistratieType registratieType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "huwelijkstype_id", nullable = false)
    private MarriageTypeEntity huwelijkstype;

    @Enumerated(EnumType.STRING)
    @Column(name = "taal")
    private CeremonieTaal taal;

    @Column(name = "aantal_bezoekers")
    private Integer aantalBezoekers;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "locatie_id")
    private TrouwlocatieEntity locatie;

    @OneToOne(mappedBy = "dossier", cascade = CascadeType.ALL, orphanRemoval = true)
    private VrijeTrouwlocatieEntity vrijeTrouwlocatie;

    @OneToMany(mappedBy = "dossier", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("volgorde ASC")
    private final List<HuwelijksDossiersPartnerEntity> partners = new ArrayList<>();

    @OneToMany(mappedBy = "dossier", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<BetalingEntity> betalingen = new ArrayList<>();

    @OneToMany(mappedBy = "dossier", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private final List<BetaalmutatieEntity> betaalmutaties = new ArrayList<>();

    @Column(name = "ringen_uitwisselen", nullable = false)
    private boolean ringenUitwisselen = false;

    @Column(name = "muziek", nullable = false)
    private boolean muziek = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trouwboekje_id")
    private TrouwboekjeEntity trouwboekje;

    @Column(name = "internationale_akte", nullable = false)
    private boolean internationaleAkte = false;

    @Column(name = "extras_doorlopen", nullable = false)
    private boolean extrasDoorlopen = false;

    @Column(name = "internationale_akte_prijs")
    @Convert(converter = BedragAttributeConverter.class)
    private Bedrag internationaleAktePrijs;

    @Column(name = "aangemaakt_op", nullable = false)
    private LocalDateTime aangemaaktOp = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private DossierStatus status = DossierStatus.CONCEPT;

    @Column(name = "behandelaar")
    private String behandelaar;

    @OneToMany(mappedBy = "dossier", cascade = CascadeType.ALL)
    private List<DossierWorkflowHistorieEntity> workflowHistorie = new ArrayList<>();

    public String getBehandelaar() {
        return behandelaar;
    }

    public void legWorkflowVast(DossierStatus nieuweStatus, String nieuweBehandelaar, String actor,
                                LocalDateTime tijdstip) {
        // De historie noemt de behandelaar bij elke toewijzing en bij elke andere wissel, zoals bij een import
        boolean behandelaarVastleggen = nieuweStatus == DossierStatus.TOEGEWEZEN
                || !Objects.equals(behandelaar, nieuweBehandelaar);
        status = nieuweStatus;
        behandelaar = nieuweBehandelaar;
        workflowHistorie.add(new DossierWorkflowHistorieEntity(this, nieuweStatus, actor, tijdstip,
                behandelaarVastleggen ? nieuweBehandelaar : null));
    }

    public void annuleerWorkflow(String actor, LocalDateTime tijdstip) {
        if (status != DossierStatus.GEANNULEERD) {
            legWorkflowVast(DossierStatus.GEANNULEERD, behandelaar, actor, tijdstip);
        }
    }

    @Column(name = "ingediend_op")
    private LocalDateTime ingediendOp;

    @Enumerated(EnumType.STRING)
    @Column(name = "kanaal", nullable = false, updatable = false)
    private AanmaakKanaal kanaal;

    /**
     * De medewerker die het dossier aan de balie, in een videogesprek of met een import aanmaakte; {@code null} bij
     * {@link AanmaakKanaal#ONLINE}.
     */
    @Column(name = "aangemaakt_door", updatable = false)
    private String aangemaaktDoor;

    protected HuwelijksDossierEntity() {
    }

    public HuwelijksDossierEntity(String dossiernummer, AanmaakKanaal kanaal, String aangemaaktDoor) {
        this.dossiernummer = Objects.requireNonNull(dossiernummer);
        this.kanaal = kanaal;
        this.aangemaaktDoor = aangemaaktDoor;
    }

    public Long getId() {
        return id;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getDossiernummer() {
        return dossiernummer;
    }

    public RegistratieType getRegistratieType() {
        return registratieType;
    }

    public CeremonieSoort getCeremonieSoort() {
        return huwelijkstype.getSoort();
    }

    public MarriageTypeEntity getHuwelijkstype() {
        return huwelijkstype;
    }

    public TrouwlocatieEntity getLocatie() {
        return locatie;
    }

    public VrijeTrouwlocatieEntity getVrijeTrouwlocatie() {
        return vrijeTrouwlocatie;
    }

    public List<HuwelijksDossiersPartnerEntity> getPartners() {
        return partners;
    }

    /**
     * Voegt een partner toe die zich online met DigiD heeft geÃ¯dentificeerd; de eerste partner krijgt
     * volgorde 1, de tweede volgorde 2.
     *
     * @param brpNaam de naam uit de BRP, voor de dossierslijst; {@code null} wanneer de BRP die niet gaf
     * @throws IllegalStateException wanneer het dossier al twee partners heeft
     */
    public void voegPartnerToe(BurgerServiceNummer bsn, String brpNaam) {
        voegToe(bsn, null, brpNaam, null);
    }

    /**
     * Voegt een partner met BSN toe van wie een medewerker de identiteit heeft gecontroleerd.
     *
     * @param brpNaam de naam uit de BRP, voor de dossierslijst; {@code null} wanneer de BRP die niet gaf
     * @throws IllegalStateException wanneer het dossier al twee partners heeft
     */
    public void voegPartnerToe(BurgerServiceNummer bsn, String brpNaam, String identiteitGecontroleerdDoor) {
        voegToe(bsn, null, brpNaam, identiteitGecontroleerdDoor);
    }

    /**
     * Voegt een partner zonder BSN toe, van wie een medewerker de identiteit heeft gecontroleerd. De
     * persoonsgegevens komen dan niet uit de BRP: de aanroeper legt ze vast op de teruggegeven partner.
     *
     * @throws IllegalStateException wanneer het dossier al twee partners heeft, of nog geen partner met BSN
     */
    public HuwelijksDossiersPartnerEntity voegPartnerZonderBsnToe(BuitenlandsPersoonsnummer persoonsnummer,
                                                                  String identiteitGecontroleerdDoor) {
        if (partners.isEmpty()) {
            throw new IllegalStateException("De eerste partner van dossier " + uuid + " moet een BSN hebben");
        }
        return voegToe(null, persoonsnummer, null, identiteitGecontroleerdDoor);
    }

    private HuwelijksDossiersPartnerEntity voegToe(BurgerServiceNummer bsn, BuitenlandsPersoonsnummer persoonsnummer,
                                                   String brpNaam, String identiteitGecontroleerdDoor) {
        if (partners.size() >= 2) {
            throw new IllegalStateException("Dossier " + uuid + " heeft al twee partners");
        }
        HuwelijksDossiersPartnerEntity partner = new HuwelijksDossiersPartnerEntity(
                this, partners.size() + 1, bsn, persoonsnummer, brpNaam, identiteitGecontroleerdDoor);
        partners.add(partner);
        return partner;
    }

    /**
     * Start een betaalpoging voor de aanvraag zelf.
     */
    public BetalingEntity startRegistratieBetaling(String betalingskenmerk, Bedrag bedrag,
                                                   BurgerServiceNummer betalerBsn, LocalDateTime gestartOp) {
        return voegBetalingToe(new BetalingEntity(this, null, betalingskenmerk, bedrag, betalerBsn, gestartOp));
    }

    /**
     * Start een betaalpoging voor een betaalmutatie van dit dossier.
     *
     * @param bedrag wat er voor de mutatie nog te betalen is: minder dan het bedrag van de mutatie als een deel
     *               verrekend is (zie {@link BetaalSaldo#teBetalen(long)})
     */
    public BetalingEntity startMutatieBetaling(BetaalmutatieEntity betaalmutatie, Bedrag bedrag,
                                               String betalingskenmerk, BurgerServiceNummer betalerBsn,
                                               LocalDateTime gestartOp) {
        if (!betaalmutatie.getDossier().getId().equals(id)) {
            throw new IllegalArgumentException("Betaalmutatie " + betaalmutatie.getId() + " hoort niet bij dossier " + uuid);
        }
        return voegBetalingToe(new BetalingEntity(this, betaalmutatie, betalingskenmerk, bedrag, betalerBsn,
                gestartOp));
    }

    /**
     * Legt een betaling aan de balie vast, voor de aanvraag ({@code betaalmutatie} is {@code null}) of voor een
     * betaalmutatie van dit dossier.
     */
    public BetalingEntity registreerBaliebetaling(BetaalmutatieEntity betaalmutatie, Bedrag bedrag,
                                                  String vastgelegdDoor, DossierBestandEntity betaalbewijs,
                                                  LocalDateTime vastgelegdOp) {
        if (betaalmutatie != null && !betaalmutatie.getDossier().getId().equals(id)) {
            throw new IllegalArgumentException("Betaalmutatie " + betaalmutatie.getId() + " hoort niet bij dossier " + uuid);
        }
        return voegBetalingToe(new BetalingEntity(this, betaalmutatie, bedrag, vastgelegdDoor, betaalbewijs,
                vastgelegdOp));
    }

    private BetalingEntity voegBetalingToe(BetalingEntity betaling) {
        betalingen.add(betaling);
        return betaling;
    }

    public List<BetalingEntity> getBetalingen() {
        return betalingen;
    }

    /** Of er een online betaling van de registratie loopt waarvan de uitslag nog niet binnen is. */
    public boolean heeftLopendeRegistratieBetaling() {
        return betalingen.stream().anyMatch(betaling -> betaling.getSoort() == BetaalSoort.REGISTRATIE
                && betaling.getStatus() == BetalingStatus.GESTART);
    }

    /**
     * Voegt een bedrag toe dat het paar nog moet betalen. Bij een concept hoort het bij de aanvraag: het paar betaalt
     * het dan mee bij het indienen.
     *
     * @param prijswijziging of het bedrag het verschil is doordat het dossier duurder werd (zit dan in de
     *                       totaalprijs), of een handmatige mutatie bovenop de totaalprijs
     */
    public BetaalmutatieEntity voegBetaalmutatieToe(String omschrijving, Bedrag bedrag, boolean prijswijziging,
                                                    String aangemaaktDoor, LocalDateTime aangemaaktOp) {
        BetaalmutatieEntity mutatie = new BetaalmutatieEntity(this, omschrijving, bedrag, prijswijziging,
                status == DossierStatus.CONCEPT, aangemaaktDoor, aangemaaktOp);
        betaalmutaties.add(mutatie);
        return mutatie;
    }

    public List<BetaalmutatieEntity> getBetaalmutaties() {
        return betaalmutaties;
    }

    /** Of er een gelukte betaling voor de mutatie is: een eigen betaling, of die van de aanvraag waar hij bij hoort. */
    public boolean isBetaald(BetaalmutatieEntity mutatie) {
        return betalingen.stream().anyMatch(betaling -> hoortBij(betaling, mutatie)
                && betaling.getStatus() == BetalingStatus.GELUKT);
    }

    /**
     * Of de mutatie nog weg mag: alleen zolang er geen betaling voor is gestart. Een mislukte betaling van de aanvraag
     * telt niet mee: de volgende poging gaat over het bedrag van dat moment.
     */
    public boolean isVerwijderbaar(BetaalmutatieEntity mutatie) {
        return betalingen.stream().noneMatch(betaling -> hoortBij(betaling, mutatie)
                && (betaling.getSoort() == BetaalSoort.MUTATIE || betaling.getStatus() != BetalingStatus.MISLUKT));
    }

    /** Op id, niet op objectidentiteit: {@code getBetaalmutatie()} kan een Hibernate-proxy zijn. */
    private static boolean hoortBij(BetalingEntity betaling, BetaalmutatieEntity mutatie) {
        if (betaling.getSoort() == BetaalSoort.REGISTRATIE) {
            return mutatie.isBijAanvraag();
        }
        return betaling.getBetaalmutatie() != null && betaling.getBetaalmutatie().getId().equals(mutatie.getId());
    }

    /**
     * Wat het dossier kost tegenover wat er betaald is, met wat er per betaalmutatie nog te betalen is.
     *
     * @param samenvatting de samenvatting van dit dossier, voor de totaalprijs en of er een afspraak is
     */
    public BetaalSaldo saldo(DossierSamenvattingDto samenvatting) {
        Bedrag betaald = betalingen.stream()
                .filter(betaling -> betaling.getStatus() == BetalingStatus.GELUKT)
                .map(BetalingEntity::getBedrag)
                .reduce(Bedrag.ZERO, Bedrag::plus);
        Bedrag totaalPrijs = samenvatting.totalPrijs() != null ? samenvatting.totalPrijs() : Bedrag.ZERO;
        return BetaalSaldo.bereken(totaalPrijs, samenvatting.datumTijdHuwelijk() != null, betaald,
                betaalmutaties.stream()
                        .map(mutatie -> new BetaalSaldo.Mutatie(mutatie.getId(), mutatie.getBedrag(),
                                mutatie.isPrijswijziging(), isBetaald(mutatie)))
                        .toList());
    }

    /**
     * Verwijdert een betaalmutatie waarvoor nog geen betaling is gestart.
     *
     * @throws IllegalStateException wanneer er al een betaling voor de mutatie is gestart
     */
    public void verwijderBetaalmutatie(long betaalmutatieId) {
        BetaalmutatieEntity mutatie = betaalmutaties.stream()
                .filter(m -> m.getId() == betaalmutatieId)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Betaalmutatie " + betaalmutatieId + " hoort niet bij dossier " + uuid));
        if (!isVerwijderbaar(mutatie)) {
            throw new IllegalStateException("Voor betaalmutatie " + betaalmutatieId + " is al een betaling gestart");
        }
        betaalmutaties.remove(mutatie);
    }

    /**
     * Wijzigt het soort registratie en de ceremonie. Muziek kan alleen bij een grote ceremonie, een internationale
     * akte alleen bij een huwelijk. Een eerder opgegeven aantal bezoekers vervalt wanneer het niet binnen de grenzen
     * van de nieuwe ceremonie past.
     */
    public void wijzigCeremonie(RegistratieType registratieType, MarriageTypeEntity huwelijkstype,
                                TrouwlocatieEntity locatie) {
        CeremonieSoort ceremonieSoort = huwelijkstype.getSoort();
        boolean zelfdeVrijeLocatie = ceremonieSoort == CeremonieSoort.GROOT
                && this.locatie != null && locatie != null
                && Objects.equals(this.locatie.getId(), locatie.getId());
        this.registratieType = registratieType;
        this.huwelijkstype = Objects.requireNonNull(huwelijkstype);
        this.locatie = locatie;
        if (!zelfdeVrijeLocatie) {
            this.vrijeTrouwlocatie = null;
        }
        if (ceremonieSoort != CeremonieSoort.GROOT) {
            this.muziek = false;
        }
        if (registratieType != RegistratieType.HUWELIJK) {
            this.internationaleAkte = false;
        }
        if (ceremonieSoort == CeremonieSoort.KLEIN) {
            stelAantalBezoekersKleinIn();
        } else if (aantalBezoekers != null && (aantalBezoekers < ceremonieSoort.getMinAantalBezoekers()
                || aantalBezoekers > ceremonieSoort.getMaxAantalBezoekers())) {
            this.aantalBezoekers = null;
        }
    }

    /**
     * Wist de extra's en het aantal bezoekers, zodat de burger ze na het kiezen van een andere ceremonie opnieuw
     * invult. De stap Extra's telt daarna weer als niet doorlopen. Bij een kleine ceremonie ligt het aantal bezoekers
     * vast; dat wordt opnieuw ingesteld in plaats van gewist.
     */
    public void wisExtrasEnAantalBezoekers() {
        this.ringenUitwisselen = false;
        this.muziek = false;
        this.trouwboekje = null;
        this.internationaleAkte = false;
        this.extrasDoorlopen = false;
        // Een kleine ceremonie heeft altijd een vast aantal bezoekers.
        if (getCeremonieSoort() == CeremonieSoort.KLEIN) {
            stelAantalBezoekersKleinIn();
        } else {
            this.aantalBezoekers = null;
        }
    }

    public CeremonieTaal getTaal() {
        return taal;
    }

    public void wijzigTaal(CeremonieTaal taal) {
        this.taal = taal;
        if (getCeremonieSoort() == CeremonieSoort.KLEIN) {
            stelAantalBezoekersKleinIn();
        }
    }

    private void stelAantalBezoekersKleinIn() {
        this.aantalBezoekers = taal == CeremonieTaal.ANDERS ? 5 : 4;
    }

    public Integer getAantalBezoekers() {
        return aantalBezoekers;
    }

    /**
     * Legt het aantal bezoekers vast.
     *
     * @throws IllegalArgumentException wanneer het aantal buiten het minimum en maximum van de ceremonie ligt
     */
    public void wijzigAantalBezoekers(int aantalBezoekers) {
        CeremonieSoort ceremonieSoort = getCeremonieSoort();
        if (aantalBezoekers < ceremonieSoort.getMinAantalBezoekers() || aantalBezoekers > ceremonieSoort.getMaxAantalBezoekers()) {
            throw new IllegalArgumentException("Aantal bezoekers " + aantalBezoekers
                    + " is niet toegestaan bij ceremonie " + ceremonieSoort);
        }
        if (ceremonieSoort == CeremonieSoort.KLEIN) {
            stelAantalBezoekersKleinIn();
        } else {
            this.aantalBezoekers = aantalBezoekers;
        }
    }

    /**
     * Kiest de vrije locatie met de gegevens van de locatie die het paar zelf kiest. Heeft het dossier al een vrije
     * locatie, dan worden de gegevens bijgewerkt.
     */
    public void kiesVrijeTrouwlocatie(TrouwlocatieEntity locatie, SaveVrijeTrouwlocatieDto gegevens) {
        if (getCeremonieSoort() != CeremonieSoort.GROOT) {
            throw new IllegalStateException("Een vrije trouwlocatie is alleen mogelijk bij een grote ceremonie");
        }
        if (locatie == null || !locatie.isVrijeLocatie()) {
            throw new IllegalArgumentException("De beheerde locatie moet een vrije locatie zijn");
        }
        this.locatie = locatie;
        if (vrijeTrouwlocatie == null) {
            vrijeTrouwlocatie = new VrijeTrouwlocatieEntity(this, gegevens);
        } else {
            vrijeTrouwlocatie.wijzig(gegevens);
        }
    }

    public void keurVrijeTrouwlocatieGoed() {
        if (vrijeTrouwlocatie == null) {
            throw new IllegalStateException("Dit dossier heeft geen vrije trouwlocatie");
        }
        vrijeTrouwlocatie.keurGoed();
    }

    /**
     * Wijzigt de extra's. Muziek kan alleen bij een grote ceremonie, een internationale akte alleen bij een
     * huwelijk; zo'n keuze wordt anders genegeerd.
     */
    public void wijzigExtras(boolean ringenUitwisselen, boolean muziek, TrouwboekjeEntity trouwboekje,
                             boolean internationaleAkte) {
        this.ringenUitwisselen = ringenUitwisselen;
        this.muziek = getCeremonieSoort() == CeremonieSoort.GROOT && muziek;
        this.trouwboekje = trouwboekje;
        this.internationaleAkte = registratieType == RegistratieType.HUWELIJK && internationaleAkte;
    }

    /**
     * Legt vast dat de burger de (optionele) stap Extra’s heeft doorlopen.
     */
    public void markeerExtrasDoorlopen() {
        this.extrasDoorlopen = true;
    }

    public boolean isExtrasDoorlopen() {
        return extrasDoorlopen;
    }

    public boolean isRingenUitwisselen() {
        return ringenUitwisselen;
    }

    public boolean isMuziek() {
        return muziek;
    }

    public TrouwboekjeEntity getTrouwboekje() {
        return trouwboekje;
    }

    public boolean isInternationaleAkte() {
        return internationaleAkte;
    }

    public Bedrag getInternationaleAktePrijs() {
        return internationaleAktePrijs;
    }

    public void setInternationaleAktePrijs(Bedrag internationaleAktePrijs) {
        this.internationaleAktePrijs = internationaleAktePrijs;
    }

    public LocalDateTime getAangemaaktOp() {
        return aangemaaktOp;
    }

    public void setAangemaaktOp(LocalDateTime aangemaaktOp) {
        this.aangemaaktOp = aangemaaktOp;
    }

    public AanmaakKanaal getKanaal() {
        return kanaal;
    }

    public String getAangemaaktDoor() {
        return aangemaaktDoor;
    }

    public DossierStatus getStatus() {
        return status;
    }

    public LocalDateTime getIngediendOp() {
        return ingediendOp;
    }

    public void setIngediendOp(LocalDateTime ingediendOp) {
        this.ingediendOp = ingediendOp;
    }
}
