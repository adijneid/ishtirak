package org.example.ishtirak.server.service;

import org.example.ishtirak.common.dto.TariffRequest;
import org.example.ishtirak.common.dto.TariffResponse;
import org.example.ishtirak.server.exception.ConflictException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.mapper.TariffMapper;
import org.example.ishtirak.server.model.TariffMonth;
import org.example.ishtirak.server.repository.InvoiceRepository;
import org.example.ishtirak.server.repository.TariffMonthRepository;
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

    public TariffService(TariffMonthRepository repository, InvoiceRepository invoiceRepository, TariffMapper mapper) {
        this.repository = repository;
        this.invoiceRepository = invoiceRepository;
        this.mapper = mapper;
    }

    /** All tariffs, newest month first, each flagged locked if its month is already invoiced. */
    @Transactional(readOnly = true)
    public List<TariffResponse> findAll() {
        return repository.findAllByOrderByBillingMonthDesc().stream()
                .map(t -> mapper.toResponse(t, isLocked(t.getBillingMonth())))
                .toList();
    }

    /** Creates the tariff of a month. Throws 409 DUPLICATE_MONTH. */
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
     * Throws 404 NOT_FOUND, 409 TARIFF_LOCKED, 409 DUPLICATE_MONTH.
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
    /** Loads the entity or throws 404 NOT_FOUND. */
    public TariffMonth findEntity(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tariff not found: " + id));
    }

    private boolean isLocked(LocalDate month) {
        return invoiceRepository.existsActiveForMonth(month);
    }
}
