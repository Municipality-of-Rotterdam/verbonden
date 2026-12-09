package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerZonderBrpNaam;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierPartnerRepository;
import nl.rotterdam.verbonden.core.identity.PersonInfo;
import nl.rotterdam.verbonden.core.identity.PersonLookupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
class PartnerBrpNaamServiceImpl implements PartnerBrpNaamService {

    private static final Logger LOG = LoggerFactory.getLogger(PartnerBrpNaamServiceImpl.class);

    private final DossierPartnerRepository dossierPartnerRepository;
    private final PersonLookupService personLookupService;
    private final TransactionTemplate transactionTemplate;

    PartnerBrpNaamServiceImpl(DossierPartnerRepository dossierPartnerRepository,
                              PersonLookupService personLookupService,
                              PlatformTransactionManager transactionManager) {
        this.dossierPartnerRepository = dossierPartnerRepository;
        this.personLookupService = personLookupService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public int vulOntbrekendeNamenAan() {
        List<PartnerZonderBrpNaam> partners = transactionTemplate.execute(status ->
                dossierPartnerRepository.findPartnersZonderBrpNaam());
        int aangevuld = 0;
        for (PartnerZonderBrpNaam partner : Objects.requireNonNull(partners)) {
            try {
                // De BRP buiten de transactie bevragen, zodat een trage BRP geen databaseverbinding vasthoudt.
                Optional<String> naam = personLookupService.findByBsn(partner.bsn()).map(PersonInfo::naam);
                if (naam.isPresent()) {
                    transactionTemplate.executeWithoutResult(status ->
                            dossierPartnerRepository.findById(partner.partnerId())
                                    .ifPresent(entity -> entity.setBrpNaam(naam.get())));
                    aangevuld++;
                }
            } catch (RuntimeException e) {
                // Eén partner die misgaat, mag de rest niet tegenhouden.
                LOG.warn("Naam uit de BRP vastleggen voor partner {} is mislukt", partner.partnerId(), e);
            }
        }
        return aangevuld;
    }
}
