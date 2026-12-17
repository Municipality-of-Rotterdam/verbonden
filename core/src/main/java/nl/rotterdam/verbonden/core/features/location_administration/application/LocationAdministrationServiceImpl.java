package nl.rotterdam.verbonden.core.features.location_administration.application;

import nl.rotterdam.verbonden.core.features.location_administration.domain.ChangeBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ChangeLocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ChangeNietBeschikbareDagDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateLocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateNietBeschikbareDagDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListNietBeschikbareDagDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.VrijeLocatieBestaatAlException;
import nl.rotterdam.verbonden.core.features.location_administration.repository.BeschikbaarheidRepository;
import nl.rotterdam.verbonden.core.features.location_administration.repository.LocatieRepository;
import nl.rotterdam.verbonden.core.features.location_administration.repository.NietBeschikbareDagRepository;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.persistence.LocatieBeschikbaarheidEntity;
import nl.rotterdam.verbonden.core.persistence.LocatieNietBeschikbareDagEntity;
import nl.rotterdam.verbonden.core.persistence.TrouwlocatieEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
class LocationAdministrationServiceImpl implements LocationAdministrationService {

    private final LocatieRepository locatieRepository;
    private final BeschikbaarheidRepository beschikbaarheidRepository;
    private final NietBeschikbareDagRepository nietBeschikbareDagRepository;
    private final CurrentUserProvider currentUserProvider;

    LocationAdministrationServiceImpl(LocatieRepository locatieRepository,
                                      BeschikbaarheidRepository beschikbaarheidRepository,
                                      NietBeschikbareDagRepository nietBeschikbareDagRepository,
                                      CurrentUserProvider currentUserProvider) {
        this.locatieRepository = locatieRepository;
        this.beschikbaarheidRepository = beschikbaarheidRepository;
        this.nietBeschikbareDagRepository = nietBeschikbareDagRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ListLocatieDto> findAll(Pageable pageable) {
        return locatieRepository.findAllProjected(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListLocatieDto> findAllLocaties() {
        return locatieRepository.findAllProjectedUnpaged();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChangeLocatieDto> findById(long id) {
        return locatieRepository.findById(id).map(this::toChangeDto);
    }

    @Override
    @Transactional
    public long create(CreateLocatieDto dto) {
        if (dto.vrijeLocatie() && locatieRepository.existsByVrijeLocatieTrue()) {
            throw new VrijeLocatieBestaatAlException();
        }
        TrouwlocatieEntity entity = new TrouwlocatieEntity();
        entity.setNaam(dto.naam());
        entity.setFotoUrl(dto.fotoUrl());
        entity.setOmschrijving(dto.omschrijving());
        entity.setDetailUrl(dto.detailUrl());
        entity.setVrijeLocatie(dto.vrijeLocatie());
        return locatieRepository.save(entity).getId();
    }

    @Override
    @Transactional
    public void update(ChangeLocatieDto dto) {
        TrouwlocatieEntity entity = locatieRepository.findById(dto.id())
                .orElseThrow(() -> new IllegalArgumentException("Trouwlocatie niet gevonden: " + dto.id()));
        if (dto.vrijeLocatie() && locatieRepository.existsByVrijeLocatieTrueAndIdNot(dto.id())) {
            throw new VrijeLocatieBestaatAlException();
        }
        entity.setNaam(dto.naam());
        entity.setFotoUrl(dto.fotoUrl());
        entity.setOmschrijving(dto.omschrijving());
        entity.setDetailUrl(dto.detailUrl());
        entity.setVrijeLocatie(dto.vrijeLocatie());
        locatieRepository.save(entity);
    }

    @Override
    @Transactional
    public void delete(long id) {
        locatieRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public long count() {
        return locatieRepository.count();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListBeschikbaarheidDto> findBeschikbaarheden(long locatieId) {
        return beschikbaarheidRepository.findByLocatieId(locatieId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChangeBeschikbaarheidDto> findBeschikbaarheidById(long id) {
        return beschikbaarheidRepository.findById(id).map(this::toChangeBeschikbaarheidDto);
    }

    @Override
    @Transactional
    public long createBeschikbaarheid(CreateBeschikbaarheidDto dto) {
        TrouwlocatieEntity locatie = locatieRepository.findById(dto.locatieId())
                .orElseThrow(() -> new IllegalArgumentException("Trouwlocatie niet gevonden: " + dto.locatieId()));
        LocatieBeschikbaarheidEntity entity = new LocatieBeschikbaarheidEntity();
        entity.setLocatie(locatie);
        entity.setCeremonieSoort(dto.ceremonieSoort());
        entity.setDagVanDeWeek(dto.dagVanDeWeek());
        entity.setStartTijd(dto.startTijd());
        entity.setEindTijd(dto.eindTijd());
        entity.setDuurInMinuten(dto.duurInMinuten());
        entity.setPrijs(dto.prijs());
        entity.setIngangsdatum(dto.ingangsdatum());
        entity.setEinddatum(dto.einddatum());
        return beschikbaarheidRepository.save(entity).getId();
    }

    @Override
    @Transactional
    public void updateBeschikbaarheid(ChangeBeschikbaarheidDto dto) {
        LocatieBeschikbaarheidEntity entity = beschikbaarheidRepository.findById(dto.id())
                .orElseThrow(() -> new IllegalArgumentException("Beschikbaarheid niet gevonden: " + dto.id()));
        entity.setCeremonieSoort(dto.ceremonieSoort());
        entity.setDagVanDeWeek(dto.dagVanDeWeek());
        entity.setStartTijd(dto.startTijd());
        entity.setEindTijd(dto.eindTijd());
        entity.setDuurInMinuten(dto.duurInMinuten());
        entity.setPrijs(dto.prijs());
        entity.setIngangsdatum(dto.ingangsdatum());
        entity.setEinddatum(dto.einddatum());
        beschikbaarheidRepository.save(entity);
    }

    @Override
    @Transactional
    public void deleteBeschikbaarheid(long id) {
        beschikbaarheidRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListNietBeschikbareDagDto> findNietBeschikbareDagen(long locatieId) {
        return nietBeschikbareDagRepository.findByLocatieId(locatieId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChangeNietBeschikbareDagDto> findNietBeschikbareDagById(long id) {
        return nietBeschikbareDagRepository.findById(id).map(this::toChangeNietBeschikbareDagDto);
    }

    @Override
    @Transactional
    public long createNietBeschikbareDag(CreateNietBeschikbareDagDto dto) {
        TrouwlocatieEntity locatie = locatieRepository.findById(dto.locatieId())
                .orElseThrow(() -> new IllegalArgumentException("Trouwlocatie niet gevonden: " + dto.locatieId()));
        LocatieNietBeschikbareDagEntity entity = new LocatieNietBeschikbareDagEntity();
        entity.setLocatie(locatie);
        entity.setDatum(dto.datum());
        entity.setReden(dto.reden());
        entity.setLaatsteWijzigDatum(LocalDateTime.now());
        entity.setUserid(currentUserProvider.getCurrentUser().getUserId());
        return nietBeschikbareDagRepository.save(entity).getId();
    }

    @Override
    @Transactional
    public void updateNietBeschikbareDag(ChangeNietBeschikbareDagDto dto) {
        LocatieNietBeschikbareDagEntity entity = nietBeschikbareDagRepository.findById(dto.id())
                .orElseThrow(() -> new IllegalArgumentException("Niet beschikbare dag niet gevonden: " + dto.id()));
        entity.setDatum(dto.datum());
        entity.setReden(dto.reden());
        entity.setLaatsteWijzigDatum(LocalDateTime.now());
        entity.setUserid(currentUserProvider.getCurrentUser().getUserId());
        nietBeschikbareDagRepository.save(entity);
    }

    @Override
    @Transactional
    public void deleteNietBeschikbareDag(long id) {
        nietBeschikbareDagRepository.deleteById(id);
    }

    private ChangeLocatieDto toChangeDto(TrouwlocatieEntity entity) {
        return new ChangeLocatieDto(entity.getId(), entity.getNaam(), entity.getFotoUrl(),
                entity.getOmschrijving(), entity.getDetailUrl(), entity.isVrijeLocatie());
    }

    private ChangeBeschikbaarheidDto toChangeBeschikbaarheidDto(LocatieBeschikbaarheidEntity entity) {
        return new ChangeBeschikbaarheidDto(
                entity.getId(),
                entity.getCeremonieSoort(),
                entity.getDagVanDeWeek(),
                entity.getStartTijd(),
                entity.getEindTijd(),
                entity.getDuurInMinuten(),
                entity.getPrijs(),
                entity.getIngangsdatum(),
                entity.getEinddatum()
        );
    }

    private ChangeNietBeschikbareDagDto toChangeNietBeschikbareDagDto(LocatieNietBeschikbareDagEntity entity) {
        return new ChangeNietBeschikbareDagDto(
                entity.getId(),
                entity.getDatum(),
                entity.getReden()
        );
    }
}
