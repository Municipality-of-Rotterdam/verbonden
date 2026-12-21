package nl.rotterdam.verbonden.core.features.dossier_mail.application;

import jakarta.mail.Address;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import nl.rotterdam.verbonden.core.config.MailConfig;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.InzageActie;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierInzageRepository;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.CreateHandmatigeDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.DossierMailPogingStatus;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.DossierMailStatus;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.DossierMailType;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.HandmatigeMailBijlageDto;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.HandmatigeMailInstellingenDto;
import nl.rotterdam.verbonden.core.features.dossier_mail.repository.DossierMailRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.GetuigeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SidebarExtraItemDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.DossierRepository;
import nl.rotterdam.verbonden.core.persistence.DossierMailBijlageEntity;
import nl.rotterdam.verbonden.core.persistence.DossierMailEntity;
import nl.rotterdam.verbonden.core.persistence.DossierInzageEntity;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import nl.rotterdam.verbonden.core.identity.AuthenticatedUser;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.identity.Roles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.HtmlUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
class DossierMailServiceImpl implements DossierMailService {

    private static final Logger LOG = LoggerFactory.getLogger(DossierMailServiceImpl.class);

    private static final DateTimeFormatter DATUM_FORMAT =
            DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("nl-NL"));
    private static final DateTimeFormatter TIJD_FORMAT = DateTimeFormatter.ofPattern("HH.mm");

    private static final String BEVESTIGING_TEMPLATE = "bevestiging-indiening.html";
    private static final String BEVESTIGING_GROOT_TEMPLATE = "bevestiging-indiening-groot.html";
    private static final int MAX_FOUTMELDING_LENGTE = 1000;
    private static final int MAX_BIJLAGEN = 10;
    private static final int MAX_INHOUD_LENGTE = 100_000;
    private static final Pattern TITEL = Pattern.compile("<title>(.*?)</title>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    /** Zolang een poging bezig is, pakt geen andere verwerker dezelfde e-mail op. */
    private static final Duration POGING_TIMEOUT = Duration.ofMinutes(5);

    private final DossierMailRepository dossierMailRepository;
    private final DossierRepository dossierRepository;
    private final DossierInzageRepository dossierInzageRepository;
    private final CurrentUserProvider currentUserProvider;
    private final MarriageIntakeService marriageIntakeService;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final MailConfig mailConfig;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;
    private final MailTemplate bevestigingTemplate = MailTemplate.laad(BEVESTIGING_TEMPLATE);
    private final MailTemplate bevestigingGrootTemplate = MailTemplate.laad(BEVESTIGING_GROOT_TEMPLATE);

    DossierMailServiceImpl(DossierMailRepository dossierMailRepository,
                           DossierRepository dossierRepository,
                           DossierInzageRepository dossierInzageRepository,
                           CurrentUserProvider currentUserProvider,
                           MarriageIntakeService marriageIntakeService,
                           ObjectProvider<JavaMailSender> mailSender,
                           MailConfig mailConfig,
                           Clock clock,
                           PlatformTransactionManager transactionManager) {
        this.dossierMailRepository = dossierMailRepository;
        this.dossierRepository = dossierRepository;
        this.dossierInzageRepository = dossierInzageRepository;
        this.currentUserProvider = currentUserProvider;
        this.marriageIntakeService = marriageIntakeService;
        this.mailSender = mailSender;
        this.mailConfig = mailConfig;
        this.clock = clock;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public HandmatigeMailInstellingenDto findHandmatigeMailInstellingen() {
        return new HandmatigeMailInstellingenDto(mailConfig.getOndertekening(), mailConfig.getAntwoordAdres(),
                mailConfig.getMaxBijlagenGrootte().toBytes());
    }

    @Override
    @Transactional
    public void verstuurHandmatig(UUID dossierId, CreateHandmatigeDossierMailDto dto) {
        Authentication authenticatie = SecurityContextHolder.getContext().getAuthentication();
        AuthenticatedUser gebruiker = currentUserProvider.getCurrentUser();
        if (authenticatie == null || !authenticatie.isAuthenticated()
                || authenticatie instanceof AnonymousAuthenticationToken
                || Stream.of(Roles.MEDEWERKER, Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER)
                .noneMatch(gebruiker::hasRole)
                || gebruiker.getUserId() == null || gebruiker.getUserId().isBlank()
                || gebruiker.getUserId().length() > 255) {
            throw new AccessDeniedException("U bent niet bevoegd om een dossiermail te versturen.");
        }
        if (dto == null || dto.onderwerp() == null || dto.onderwerp().isBlank()
                || dto.onderwerp().length() > 255 || dto.onderwerp().chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Vul een onderwerp in van maximaal 255 tekens, zonder stuurtekens.");
        }
        if (dto.inhoud() == null || dto.inhoud().isBlank() || dto.inhoud().length() > MAX_INHOUD_LENGTE) {
            throw new IllegalArgumentException("Vul een bericht in van maximaal 100.000 tekens.");
        }
        List<HandmatigeMailBijlageDto> bijlagen = valideerBijlagen(dto.bijlagen());
        HuwelijksDossierEntity dossier = dossierRepository.findByUuid(dossierId)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + dossierId));
        // Alleen de partners ontvangen de e-mail. Geen vergrendeling: de e-mail gaat naar de adressen die de
        // medewerker zag, ook als een partner zijn adres op hetzelfde moment wijzigt.
        Set<String> ontvangers = marriageIntakeService.findPartnerGegevens(dossierId).stream()
                .map(PartnerGegevensDto::emailadres)
                .filter(Objects::nonNull)
                .map(Emailadres::getValue)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (ontvangers.isEmpty()) {
            throw new IllegalArgumentException("Geen van de partners heeft een e-mailadres.");
        }
        if (!ontvangers.equals(new LinkedHashSet<>(dto.ontvangers()))) {
            throw new IllegalArgumentException("De e-mailadressen zijn gewijzigd. Open het formulier opnieuw en controleer de ontvangers.");
        }
        String html = alsHtml(dto.inhoud());
        List<DossierMailBijlageEntity> opgeslagenBijlagen = bijlagen.stream()
                .map(b -> new DossierMailBijlageEntity(dossier, b.bestandsnaam(), b.contentType(), b.inhoud()))
                .toList();
        LocalDateTime nu = LocalDateTime.now(clock);
        for (String ontvanger : ontvangers) {
            dossierMailRepository.save(new DossierMailEntity(dossier, DossierMailType.HANDMATIG, afzender(),
                    ontvanger, dto.onderwerp().strip(), html, nu, gebruiker.getUserId(), opgeslagenBijlagen));
        }
        dossierInzageRepository.save(new DossierInzageEntity(
                dossierId, gebruiker.getUserId(), InzageActie.EMAIL_AANGEBODEN, nu));
    }

    /**
     * Zet platte tekst om naar HTML. Regelovergangen worden {@code <br>}, want Outlook negeert
     * {@code white-space: pre-wrap}.
     */
    private static String alsHtml(String tekst) {
        return "<div>" + HtmlUtils.htmlEscape(tekst).replaceAll("\\r\\n|\\r|\\n", "<br>\n") + "</div>";
    }

    private List<HandmatigeMailBijlageDto> valideerBijlagen(List<HandmatigeMailBijlageDto> bijlagen) {
        if (bijlagen.size() > MAX_BIJLAGEN) {
            throw new IllegalArgumentException("U kunt maximaal 10 bijlagen toevoegen.");
        }
        long maxGrootte = mailConfig.getMaxBijlagenGrootte().toBytes();
        long totaleGrootte = 0;
        List<HandmatigeMailBijlageDto> resultaat = new ArrayList<>();
        for (HandmatigeMailBijlageDto bijlage : bijlagen) {
            if (bijlage.bestandsnaam() == null || bijlage.inhoud() == null) {
                throw new IllegalArgumentException("De bijlage heeft geen naam of inhoud.");
            }
            String naam = bijlage.bestandsnaam();
            if (naam.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("De bestandsnaam mag geen stuurtekens bevatten.");
            }
            naam = naam.substring(Math.max(naam.lastIndexOf('/'), naam.lastIndexOf('\\')) + 1)
                    .strip();
            if (naam.isEmpty() || naam.length() > 255) {
                throw new IllegalArgumentException("De bestandsnaam is leeg of langer dan 255 tekens.");
            }
            byte[] inhoud = bijlage.inhoud();
            totaleGrootte += inhoud.length;
            if (inhoud.length == 0 || totaleGrootte > maxGrootte) {
                throw new IllegalArgumentException("De bijlagen zijn leeg of samen groter dan "
                        + maxGrootte / (1024 * 1024) + " MB.");
            }
            DossierBestandType type = DossierBestandType.vanBestandsnaam(naam)
                    .orElseThrow(() -> new IllegalArgumentException("Dit soort bijlage is niet toegestaan."));
            if (!type.heeftGeldigeInhoud(inhoud)) {
                throw new IllegalArgumentException("De inhoud van de bijlage past niet bij de extensie.");
            }
            resultaat.add(new HandmatigeMailBijlageDto(naam, type.getContentType(), inhoud));
        }
        return resultaat;
    }

    @Override
    @Transactional
    public void maakBevestigingsmail(UUID dossierId) {
        HuwelijksDossierEntity dossier = dossierRepository.findByUuid(dossierId)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + dossierId));
        DossierSamenvattingDto samenvatting = marriageIntakeService.findByDossierId(dossierId);
        List<PartnerGegevensDto> partners = marriageIntakeService.findPartnerGegevens(dossierId);
        List<GetuigeDto> getuigen = marriageIntakeService.findGetuigen(dossierId);
        LocalDateTime nu = LocalDateTime.now(clock);

        // Een fout bij het opstellen mag het indienen niet tegenhouden: de e-mail wordt dan als mislukt vastgelegd.
        String onderwerp = DossierMailType.BEVESTIGING_INDIENING.getLabel();
        String html = "";
        String fout = null;
        try {
            MailTemplate template = dossier.getCeremonieSoort() == CeremonieSoort.GROOT
                    ? bevestigingGrootTemplate : bevestigingTemplate;
            html = template.render(bevestigingWaarden(samenvatting, partners, getuigen));
            onderwerp = titel(html);
        } catch (RuntimeException e) {
            LOG.error("Opstellen van de bevestigingsmail voor dossier {} is mislukt", dossierId, e);
            fout = "Opstellen van de e-mail is mislukt: " + foutmelding(e);
        }

        Set<String> ontvangers = partners.stream()
                .map(PartnerGegevensDto::emailadres)
                .filter(Objects::nonNull)
                .map(Emailadres::getValue)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (ontvangers.isEmpty()) {
            DossierMailEntity mail = new DossierMailEntity(dossier, DossierMailType.BEVESTIGING_INDIENING, afzender(),
                    null, onderwerp, html, nu);
            markeerMislukt(mail, nu, fout != null ? fout : "Geen van de partners heeft een e-mailadres.");
            dossierMailRepository.save(mail);
            return;
        }
        // Eén e-mail per ontvanger, zodat een afgewezen adres of een nieuwe poging de andere partner niet raakt.
        for (String ontvanger : ontvangers) {
            DossierMailEntity mail = new DossierMailEntity(dossier, DossierMailType.BEVESTIGING_INDIENING, afzender(),
                    ontvanger, onderwerp, html, nu);
            if (fout != null) {
                markeerMislukt(mail, nu, fout);
            }
            dossierMailRepository.save(mail);
        }
    }

    /** Het onderwerp van een e-mail is de {@code <title>} van de template. */
    private static String titel(String html) {
        Matcher titel = TITEL.matcher(html);
        if (!titel.find() || titel.group(1).isBlank()) {
            throw new IllegalStateException("De e-mailtemplate heeft geen <title>");
        }
        return HtmlUtils.htmlUnescape(titel.group(1).strip());
    }

    private static void markeerMislukt(DossierMailEntity mail, LocalDateTime nu, String foutmelding) {
        mail.voegPogingToe(nu, DossierMailPogingStatus.MISLUKT, foutmelding);
        mail.setStatus(DossierMailStatus.MISLUKT);
        mail.setVolgendePogingOp(null);
    }

    @Override
    public int verwerkOpenstaandeMails() {
        List<Long> ids = transactionTemplate.execute(status ->
                dossierMailRepository.findIdsKlaarVoorVerzending(DossierMailStatus.IN_WACHT, LocalDateTime.now(clock)));
        int verwerkt = 0;
        for (long id : Objects.requireNonNull(ids)) {
            try {
                if (verwerk(id)) {
                    verwerkt++;
                }
            } catch (RuntimeException e) {
                // Eén e-mail die misgaat, mag de rest van de e-mails niet tegenhouden.
                LOG.error("Verwerken van e-mail {} is mislukt", id, e);
            }
        }
        return verwerkt;
    }

    private boolean verwerk(long mailId) {
        Zendopdracht opdracht;
        try {
            opdracht = transactionTemplate.execute(status -> claim(mailId));
        } catch (OptimisticLockingFailureException e) {
            return false;
        }
        if (opdracht == null) {
            return false;
        }

        String fout = null;
        boolean permanent = false;
        try {
            verstuur(opdracht);
        } catch (Exception e) {
            fout = foutmelding(e);
            permanent = isPermanent(e);
            LOG.warn("Verzenden van e-mail {} is mislukt: {}", mailId, fout);
        }
        String foutmelding = fout;
        boolean kanHerhalen = !permanent;
        try {
            transactionTemplate.executeWithoutResult(status -> registreerPoging(mailId, foutmelding, kanHerhalen));
        } catch (RuntimeException e) {
            if (foutmelding == null) {
                LOG.error("E-mail {} is verstuurd, maar dat kon niet worden vastgelegd. Na {} kan hij nog een keer "
                        + "worden verstuurd.", mailId, POGING_TIMEOUT, e);
            } else {
                LOG.error("De mislukte poging voor e-mail {} kon niet worden vastgelegd", mailId, e);
            }
        }
        return true;
    }

    private Zendopdracht claim(long mailId) {
        LocalDateTime nu = LocalDateTime.now(clock);
        DossierMailEntity mail = dossierMailRepository.findById(mailId).orElse(null);
        if (mail == null || mail.getStatus() != DossierMailStatus.IN_WACHT
                || mail.getVolgendePogingOp() == null || mail.getVolgendePogingOp().isAfter(nu)) {
            return null;
        }
        mail.setVolgendePogingOp(nu.plus(POGING_TIMEOUT));
        dossierMailRepository.saveAndFlush(mail);
        return new Zendopdracht(mail.getAfzender(), mail.getOntvanger(), mail.getOnderwerp(), mail.getInhoud(),
                mail.getBijlagen().stream().map(b -> new HandmatigeMailBijlageDto(
                        b.getBestandsnaam(), b.getContentType(), b.getInhoud())).toList());
    }

    private void verstuur(Zendopdracht opdracht) throws Exception {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            throw new IllegalStateException("Er is geen mailserver ingesteld (spring.mail.host).");
        }
        MimeMessage bericht = sender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(bericht, !opdracht.bijlagen().isEmpty(), "UTF-8");
        helper.setFrom(new InternetAddress(opdracht.afzender()));
        helper.setTo(new InternetAddress(opdracht.ontvanger(), true));
        helper.setSubject(opdracht.onderwerp());
        helper.setText(opdracht.inhoud(), true);
        for (HandmatigeMailBijlageDto bijlage : opdracht.bijlagen()) {
            helper.addAttachment(bijlage.bestandsnaam(), new ByteArrayResource(bijlage.inhoud()), bijlage.contentType());
        }
        sender.send(bericht);
    }

    private void registreerPoging(long mailId, String foutmelding, boolean kanHerhalen) {
        LocalDateTime nu = LocalDateTime.now(clock);
        DossierMailEntity mail = dossierMailRepository.findById(mailId).orElseThrow();
        if (foutmelding == null) {
            mail.voegPogingToe(nu, DossierMailPogingStatus.GESLAAGD, null);
            mail.setStatus(DossierMailStatus.VERZONDEN);
            mail.setVolgendePogingOp(null);
            if (mail.getMedewerker() != null) {
                dossierInzageRepository.save(new DossierInzageEntity(
                        mail.getDossier().getUuid(), mail.getMedewerker(), InzageActie.EMAIL_VERSTUURD, nu));
            }
            return;
        }
        int aantalPogingen = mail.getPogingen().size() + 1;
        if (kanHerhalen && aantalPogingen < mailConfig.getMaxPogingen()) {
            mail.voegPogingToe(nu, DossierMailPogingStatus.MISLUKT, foutmelding);
            mail.setVolgendePogingOp(nu.plus(wachttijdNaPoging(aantalPogingen)));
        } else {
            markeerMislukt(mail, nu, foutmelding);
        }
    }

    /**
     * De wachttijd na de {@code aantalPogingen}-e poging: de basiswachttijd, na elke poging vermenigvuldigd met de
     * back-off-factor, tot ten hoogste de maximale wachttijd.
     */
    private Duration wachttijdNaPoging(int aantalPogingen) {
        double millis = mailConfig.getWachttijd().toMillis()
                * Math.pow(Math.max(1.0, mailConfig.getBackOffFactor()), aantalPogingen - 1);
        long max = mailConfig.getMaxWachttijd().toMillis();
        return Duration.ofMillis(millis >= max ? max : (long) millis);
    }

    /**
     * Opnieuw proberen heeft geen zin als de mailserver het adres of het bericht zelf afwijst.
     * {@link org.springframework.mail.javamail.JavaMailSenderImpl} geeft een fout per bericht door in een
     * {@link MailSendException} zonder oorzaak, met de fout in {@link MailSendException#getMessageExceptions()}.
     */
    private static boolean isPermanent(Throwable fout) {
        for (Throwable oorzaak = fout; oorzaak != null; oorzaak = oorzaak.getCause()) {
            if (oorzaak instanceof MailParseException || oorzaak instanceof MailPreparationException
                    || oorzaak instanceof AddressException) {
                return true;
            }
            if (oorzaak instanceof SendFailedException sendFailed) {
                Address[] ongeldig = sendFailed.getInvalidAddresses();
                if (ongeldig != null && ongeldig.length > 0) {
                    return true;
                }
            }
            if (oorzaak instanceof MailSendException sendException
                    && Arrays.stream(sendException.getMessageExceptions()).anyMatch(DossierMailServiceImpl::isPermanent)) {
                return true;
            }
        }
        return false;
    }

    private static String foutmelding(Throwable fout) {
        Throwable oorzaak = fout;
        while (oorzaak.getCause() != null && oorzaak.getCause() != oorzaak) {
            oorzaak = oorzaak.getCause();
        }
        String melding = fout.getClass().getSimpleName() + ": " + fout.getMessage();
        if (oorzaak != fout) {
            melding += " (oorzaak: " + oorzaak.getClass().getSimpleName() + ": " + oorzaak.getMessage() + ")";
        }
        return melding.length() > MAX_FOUTMELDING_LENGTE ? melding.substring(0, MAX_FOUTMELDING_LENGTE) : melding;
    }

    private String afzender() {
        try {
            return new InternetAddress(mailConfig.getAfzenderAdres(), mailConfig.getAfzenderNaam(), "UTF-8")
                    .toUnicodeString();
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private Map<String, Object> bevestigingWaarden(DossierSamenvattingDto dossier,
                                                   List<PartnerGegevensDto> partners,
                                                   List<GetuigeDto> getuigen) {
        List<Map<String, Object>> partnerNamen = partners.stream()
                .map(partner -> {
                    Map<String, Object> partnerNaam = new HashMap<>();
                    partnerNaam.put("naam", naam(partner.voornamen(), partner.achternaam()));
                    partnerNaam.put("gekozenNaam", partner.gekozenAchternaam() != null
                            && !partner.gekozenAchternaam().isBlank()
                            ? naam(partner.voornamen(), partner.gekozenAchternaam()) : null);
                    return partnerNaam;
                })
                .toList();
        List<Map<String, Object>> extras = new ArrayList<>();
        for (SidebarExtraItemDto extra : dossier.extras() == null ? List.<SidebarExtraItemDto>of() : dossier.extras()) {
            Map<String, Object> item = new HashMap<>();
            item.put("naam", extra.naam());
            item.put("prijs", euro(extra.prijs()));
            extras.add(item);
        }

        Map<String, Object> waarden = new HashMap<>();
        waarden.put("afzenderNaam", mailConfig.getAfzenderNaam());
        waarden.put("aanhef", partners.stream()
                .map(partner -> naam(partner.voornamen(), partner.achternaam()))
                .filter(naam -> !naam.isBlank())
                .collect(Collectors.collectingAndThen(Collectors.joining(" en "),
                        aanhef -> aanhef.isBlank() ? "aanvrager" : aanhef)));
        waarden.put("registratieType", dossier.registratieType().getLabel());
        waarden.put("registratieTypeTekst", dossier.registratieType() == RegistratieType.HUWELIJK
                ? "trouwen" : "een geregistreerd partnerschap aan");
        waarden.put("registratieTypeOnderwerp", dossier.registratieType() == RegistratieType.HUWELIJK
                ? "huwelijk" : "geregistreerd partnerschap");
        waarden.put("huwelijkstype", dossier.huwelijkstypeTitel());
        waarden.put("taal", dossier.taal() != null ? dossier.taal().getLabel() : null);
        waarden.put("aantalBezoekers", dossier.aantalBezoekers() != null ? String.valueOf(dossier.aantalBezoekers()) : null);
        waarden.put("ceremoniePrijs", dossier.prijs() != null ? bedragMetNul(dossier.prijs()) : null);
        waarden.put("locatiePrijs", euro(dossier.locatiePrijs()));
        waarden.put("datum", dossier.datumTijdHuwelijk() != null ? dossier.datumTijdHuwelijk().format(DATUM_FORMAT) : null);
        waarden.put("tijd", dossier.datumTijdHuwelijk() != null ? dossier.datumTijdHuwelijk().format(TIJD_FORMAT) : null);
        waarden.put("locatie", dossier.huwelijksLocatie());
        waarden.put("partners", partnerNamen);
        waarden.put("getuigen", getuigen.stream().map(g -> Map.<String, Object>of("naam", g.naam() == null ? "" : g.naam())).toList());
        waarden.put("extras", extras);
        waarden.put("totaalPrijs", euro(dossier.totalPrijs()));
        // Een dossier dat geld kost, wordt pas ingediend als de betaling binnen is.
        waarden.put("betaald", dossier.totalPrijs() != null && dossier.totalPrijs().isPositive());
        waarden.put("isGroot", dossier.ceremonieSoort() == CeremonieSoort.GROOT);
        waarden.put("wijzigenUrl", mailConfig.getWijzigenUrl());
        waarden.put("wijzigenVoorwaarden", mailConfig.getWijzigenVoorwaarden());
        waarden.put("getuigenUrl", mailConfig.getGetuigenUrl());
        waarden.put("telefoonnummer", mailConfig.getTelefoonnummer());
        waarden.put("antwoordAdres", mailConfig.getAntwoordAdres());
        waarden.put("ondertekening", mailConfig.getOndertekening().lines()
                .map(regel -> Map.<String, Object>of("regel", regel))
                .toList());
        return waarden;
    }

    /**
     * Een bedrag met eurosteken, bijvoorbeeld "€ 216,60". Zonder bedrag of bij € 0 {@code null}, zodat de mail bij
     * een gratis dossier geen bedragen noemt.
     */
    private static String euro(Bedrag bedrag) {
        return bedrag != null && bedrag.isPositive() ? "€ " + bedrag.format() : null;
    }

    private static String bedragMetNul(Bedrag bedrag) {
        return bedrag.isPositive() ? "€ " + bedrag.format() : bedrag.format();
    }

    /** De niet-lege delen van een naam, gescheiden door een spatie. */
    private static String naam(String... delen) {
        return Stream.of(delen)
                .filter(Objects::nonNull)
                .filter(deel -> !deel.isBlank())
                .collect(Collectors.joining(" "));
    }

    private record Zendopdracht(String afzender, String ontvanger, String onderwerp, String inhoud,
                               List<HandmatigeMailBijlageDto> bijlagen) {
    }
}
