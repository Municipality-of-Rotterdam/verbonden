package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import jakarta.persistence.EntityManager;
import java.util.UUID;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.DossierRepository;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.repository.MarriageTypeRepository;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.repository.TrouwboekjeRepository;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import org.springframework.stereotype.Component;

@Component
public class DossierBabsVergrendeling {
    private final DossierRepository repository;
    private final EntityManager entityManager;
    private final MarriageTypeRepository marriageTypeRepository;
    private final TrouwboekjeRepository trouwboekjeRepository;

    public DossierBabsVergrendeling(DossierRepository repository, EntityManager entityManager,
                                    MarriageTypeRepository marriageTypeRepository, TrouwboekjeRepository trouwboekjeRepository) {
        this.repository = repository;
        this.entityManager = entityManager;
        this.marriageTypeRepository = marriageTypeRepository;
        this.trouwboekjeRepository = trouwboekjeRepository;
    }

    public HuwelijksDossierEntity vergrendel(UUID id) {
        // Dezelfde persistence context kan het dossier al bevatten. Bewaar eigen wijzigingen eerst en
        // ververs na het verkrijgen van de rijvergrendeling ook die bestaande instantie.
        entityManager.flush();
        HuwelijksDossierEntity dossier = repository.findByUuidVoorBabsWijziging(id)
                .orElseThrow(() -> new IllegalArgumentException("Dossier niet gevonden: " + id));
        entityManager.refresh(dossier);
        return dossier;
    }

    public void vergrendelPrijzen(HuwelijksDossierEntity dossier) {
        marriageTypeRepository.vergrendelPrijs(dossier.getCeremonieSoort().name())
                .orElseThrow(() -> new IllegalStateException("Prijs van de ceremonie ontbreekt"));
        if (dossier.getTrouwboekje() != null) {
            trouwboekjeRepository.vergrendelPrijs(dossier.getTrouwboekje().getId());
        }
    }
}
