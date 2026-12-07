package org.example.ishtirak.server.tariff;

import org.example.ishtirak.common.tariff.TariffRequest;
import org.example.ishtirak.common.tariff.TariffResponse;
import org.example.ishtirak.server.exception.ConflictException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.invoice.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Business rules for the monthly tariffs: one tariff per month, and a tariff is locked (read-only)
 * once its month has a non-voided invoice. Called by TariffController.
 */
@Service
public class TariffService {
    private final TariffMonthRepository repository;
    private final InvoiceRepository invoiceRepository;
    private final TariffMapper mapper;

    /**
     * Creates the service.
     *
     * @param repository        access to the tariff_month table
     * @param invoiceRepository used to check whether a month is already invoiced
     * @param mapper            converts between TariffMonth entities and DTOs
     */
    public TariffService(TariffMonthRepository repository, InvoiceRepository invoiceRepository, TariffMapper mapper) {
        this.repository = repository;
        this.invoiceRepository = invoiceRepository;
        this.mapper = mapper;
    }

    /**
     * All tariffs, newest month first, each flagged locked if its month is already invoiced.
     *
     * @return the tariffs; an empty list if there is none
     */
    @Transactional(readOnly = true)
    public List<TariffResponse> findAll() {
        return repository.findAllByOrderByBillingMonthDesc().stream()
                .map(t -> mapper.toResponse(t, isLocked(t.getBillingMonth())))
                .toList();
    }

    /**
     * Creates the tariff of a month.
     *
     * @param request month and prices of the new tariff
     * @return the created tariff, not locked
     * @throws ConflictException 409 DUPLICATE_MONTH if the month already has a tariff
     */
    @Transactional
    public TariffResponse create(TariffRequest request) {
        LocalDate month = request.billingMonth().atDay(1);
        if (repository.existsByBillingMonth(month)) {
            throw new ConflictException("DUPLICATE_MONTH", "A tariff for " + request.billingMonth() + " already exists");
        }
        return mapper.toResponse(repository.save(mapper.toEntity(request)), false);
    }

    /**
     * Changes a tariff while its month is not invoiced. Moving it to another month is allowed only if
     * that month has no tariff and is not invoiced either.
     *
     * @param id      id of the tariff to update
     * @param request new month and prices
     * @return the updated tariff, not locked
     * @throws ResourceNotFoundException 404 NOT_FOUND if no tariff has this id
     * @throws ConflictException         409 TARIFF_LOCKED if the tariff's month or the requested month is
     *                                   already invoiced, 409 DUPLICATE_MONTH if the requested month already
     *                                   has another tariff
     */
    @Transactional
    public TariffResponse update(Integer id, TariffRequest request) {
        TariffMonth tariff = findEntity(id);
        if (isLocked(tariff.getBillingMonth())) {
            throw new ConflictException("TARIFF_LOCKED", "The month is already invoiced, its tariff can no longer change");
        }
        LocalDate newMonth = request.billingMonth().atDay(1);
        if (repository.existsByBillingMonthAndIdNot(newMonth, id)) {
            throw new ConflictException("DUPLICATE_MONTH", "A tariff for " + request.billingMonth() + " already exists");
        }
        if (!newMonth.equals(tariff.getBillingMonth()) && isLocked(newMonth)) {
            throw new ConflictException("TARIFF_LOCKED", request.billingMonth() + " is already invoiced");
        }
        mapper.updateEntity(tariff, request);
        return mapper.toResponse(repository.save(tariff), false);
    }

    /**
     * Helpers
     */
    /**
     * Loads the entity or throws 404 NOT_FOUND.
     *
     * @param id id of the tariff
     * @return the tariff entity
     * @throws ResourceNotFoundException 404 NOT_FOUND if no tariff has this id
     */
    public TariffMonth findEntity(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tariff not found: " + id));
    }

    /**
     * Checks whether a month is already invoiced.
     *
     * @param month first day of the month
     * @return true if the month has at least one non-voided invoice
     */
    private boolean isLocked(LocalDate month) {
        return invoiceRepository.existsActiveForMonth(month);
    }
}
