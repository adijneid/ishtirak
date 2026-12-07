package org.example.ishtirak.server.zone;

import org.example.ishtirak.common.zone.ZoneRequest;
import org.example.ishtirak.common.zone.ZoneResponse;
import org.example.ishtirak.server.exception.ConflictException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.subscriber.SubscriberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Business rules for zones: unique name (case-insensitive) and no deletion while subscribers remain.
 * Called by ZoneController.
 */
@Service
public class ZoneService {
    private final ZoneRepository repository;
    private final SubscriberRepository subscriberRepository;
    private final ZoneMapper mapper;

    /**
     * Creates the service.
     *
     * @param repository           access to the zone table
     * @param subscriberRepository used to count the subscribers of a zone
     * @param mapper               converts between Zone entities and DTOs
     */
    public ZoneService(ZoneRepository repository, SubscriberRepository subscriberRepository, ZoneMapper mapper) {
        this.repository = repository;
        this.subscriberRepository = subscriberRepository;
        this.mapper = mapper;
    }

    /**
     * All zones sorted by name, each with its number of subscribers.
     *
     * @return the zones; an empty list if there is none
     */
    @Transactional(readOnly = true)
    public List<ZoneResponse> findAll() {
        return repository.findAllByOrderByNameAsc().stream()
                .map(zone -> mapper.toResponse(zone, subscriberRepository.countByZoneId(zone.getId())))
                .toList();
    }

    /**
     * Creates a zone.
     *
     * @param request name and rural flag of the new zone
     * @return the created zone, with a subscriber count of 0
     * @throws ConflictException 409 DUPLICATE_NAME if another zone has this name (case-insensitive)
     */
    @Transactional
    public ZoneResponse create(ZoneRequest request) {
        if (repository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ConflictException("DUPLICATE_NAME", "A zone named '" + request.name().trim() + "' already exists");
        }
        Zone zone = repository.save(mapper.toEntity(request));
        return mapper.toResponse(zone, 0);
    }

    /**
     * Renames a zone or changes its rural flag.
     *
     * @param id      id of the zone to update
     * @param request new name and rural flag
     * @return the updated zone with its subscriber count
     * @throws ResourceNotFoundException 404 NOT_FOUND if no zone has this id
     * @throws ConflictException         409 DUPLICATE_NAME if another zone has this name (case-insensitive)
     */
    @Transactional
    public ZoneResponse update(Integer id, ZoneRequest request) {
        Zone zone = findEntity(id);
        if (repository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw new ConflictException("DUPLICATE_NAME", "A zone named '" + request.name().trim() + "' already exists");
        }
        // issued invoices keep their snapshot amounts even if the rural flag changes
        mapper.updateEntity(zone, request);
        return mapper.toResponse(repository.save(zone), subscriberRepository.countByZoneId(id));
    }

    /**
     * Deletes a zone that has no subscribers.
     *
     * @param id id of the zone to delete
     * @throws ResourceNotFoundException 404 NOT_FOUND if no zone has this id
     * @throws ConflictException         409 ZONE_IN_USE if the zone still has subscribers
     */
    @Transactional
    public void delete(Integer id) {
        Zone zone = findEntity(id);
        if (subscriberRepository.existsByZoneId(id)) {
            throw new ConflictException("ZONE_IN_USE", "The zone still has subscribers and cannot be deleted");
        }
        repository.delete(zone);
    }

    /**
     * Helpers
     */
    /**
     * Loads the entity or throws 404 NOT_FOUND.
     *
     * @param id id of the zone
     * @return the zone entity
     * @throws ResourceNotFoundException 404 NOT_FOUND if no zone has this id
     */
    public Zone findEntity(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Zone not found: " + id));
    }
}
