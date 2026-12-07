package nl.rotterdam.verbonden.core.features.marriage_type_administration.application;

import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ChangeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.CreateMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.HuwelijkstypeInGebruikException;
import nl.rotterdam.verbonden.core.features.marriage_intake.repository.DossierRepository;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.repository.MarriageTypeRepository;
import nl.rotterdam.verbonden.core.persistence.MarriageTypeEntity;
import nl.rotterdam.verbonden.core.persistence.MarriageTypeLocationEntity;
import nl.rotterdam.verbonden.core.persistence.TrouwlocatieEntity;
import nl.rotterdam.verbonden.core.features.location_administration.repository.LocatieRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
class MarriageTypeAdministrationServiceImpl implements MarriageTypeAdministrationService {

    private final MarriageTypeRepository marriageTypeRepository;
    private final LocatieRepository locatieRepository;
    private final DossierRepository dossierRepository;

    MarriageTypeAdministrationServiceImpl(MarriageTypeRepository marriageTypeRepository,
                                          LocatieRepository locatieRepository,
                                          DossierRepository dossierRepository) {
        this.marriageTypeRepository = marriageTypeRepository;
        this.locatieRepository = locatieRepository;
        this.dossierRepository = dossierRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListMarriageTypeDto> findAll() {
        return marriageTypeRepository.findAllProjected();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChangeMarriageTypeDto> findById(long id) {
        return marriageTypeRepository.findById(id).map(this::toChangeDto);
    }

    @Override
    @Transactional
    public long create(CreateMarriageTypeDto dto) {
        MarriageTypeEntity entity = toEntity(dto);
        if (dto.locatieId() != null) {
            TrouwlocatieEntity locatie = locatieRepository.findById(dto.locatieId())
                    .orElseThrow(() -> new IllegalArgumentException("Locatie niet gevonden: " + dto.locatieId()));
            MarriageTypeLocationEntity location = new MarriageTypeLocationEntity(entity);
            location.setLocatie(locatie);
            entity.setLocation(location);
        }
        return marriageTypeRepository.save(entity).getId();
    }

    @Override
    @Transactional
    public void update(ChangeMarriageTypeDto dto) {
        MarriageTypeEntity entity = marriageTypeRepository.findByIdForUpdate(dto.id())
                .orElseThrow(() -> new IllegalArgumentException("Huwelijkstype niet gevonden: " + dto.id()));
        if (entity.getSoort() != dto.soort() && dossierRepository.existsByHuwelijkstype_Id(dto.id())) {
            throw new HuwelijkstypeInGebruikException();
        }
        entity.setTitel(dto.titel());
        entity.setTekst(dto.tekst());
        entity.setPrijs(dto.prijs());
        entity.setUrl(dto.url());
        entity.setSoort(dto.soort());
        entity.setActive(dto.active());

        if (dto.locatieId() != null) {
            TrouwlocatieEntity locatie = locatieRepository.findById(dto.locatieId())
                    .orElseThrow(() -> new IllegalArgumentException("Locatie niet gevonden: " + dto.locatieId()));
            MarriageTypeLocationEntity existingLocation = entity.getLocation();
            if (existingLocation == null) {
                existingLocation = new MarriageTypeLocationEntity(entity);
                entity.setLocation(existingLocation);
            }
            existingLocation.setLocatie(locatie);
        } else {
            entity.setLocation(null);
        }

        marriageTypeRepository.save(entity);
    }

    @Override
    @Transactional
    public void delete(long id) {
        MarriageTypeEntity entity = marriageTypeRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Huwelijkstype niet gevonden: " + id));
        if (dossierRepository.existsByHuwelijkstype_Id(id)) {
            throw new HuwelijkstypeInGebruikException();
        }
        marriageTypeRepository.delete(entity);
    }

    private ChangeMarriageTypeDto toChangeDto(MarriageTypeEntity entity) {
        Long locatieId = entity.getLocation() != null
                ? entity.getLocation().getLocatie().getId()
                : null;
        return new ChangeMarriageTypeDto(
                entity.getId(),
                entity.getSoort(),
                entity.getTitel(),
                entity.getTekst(),
                entity.getPrijs(),
                entity.getUrl(),
                locatieId,
                entity.isActive()
        );
    }

    private MarriageTypeEntity toEntity(CreateMarriageTypeDto dto) {
        MarriageTypeEntity entity = new MarriageTypeEntity();
        entity.setSoort(dto.soort());
        entity.setTitel(dto.titel());
        entity.setTekst(dto.tekst());
        entity.setPrijs(dto.prijs());
        entity.setUrl(dto.url());
        entity.setActive(dto.active());
        return entity;
    }
}
