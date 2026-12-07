package org.example.ishtirak.server.event;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.example.ishtirak.common.audit.AuditEventResponse;
import org.example.ishtirak.common.dto.PageResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for the audit trail (Audit log screen). The whole class is reserved for the
 * administrator. Controller -> AuditService -> AuditEventRepository.
 */
@RestController
@Tag(name = "Audit", description = "The audit trail written by the Kafka consumer (administrator)")
@RequestMapping("/api/audit")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {
    private final AuditService auditService;

    /**
     * Creates the controller.
     *
     * @param auditService reads the audit trail
     */
    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * GET /api/audit - admin only.
     * Optional query parameters: type (PAYMENT_RECORDED, INVOICE_VOIDED or BILLING_RUN_COMPLETED),
     * page (default 0), size (default 50, at most 100).
     * 200 with one page of the audit trail, newest event first.
     * A type that is not one of the three values is answered with 400 VALIDATION_ERROR before this
     * method runs.
     *
     * @param type kind of event to show, or absent for all kinds
     * @param page page number, starting at 0
     * @param size number of lines per page
     * @return the page with its position in the whole trail
     */
    @Operation(summary = "List the audit trail (paged)",
            description = "GET /api/audit - admin only. Optional query parameters: type (PAYMENT_RECORDED, "
                    + "INVOICE_VOIDED or BILLING_RUN_COMPLETED), page (default 0), size (default 50, at most 100). "
                    + "200 with one page of the audit trail, newest event first. Errors: 400 VALIDATION_ERROR "
                    + "(unknown type). The trail is filled by the Kafka audit consumer, so it only grows while "
                    + "the server runs with Kafka enabled.")
    @GetMapping
    public PageResponse<AuditEventResponse> getAll(@RequestParam(required = false) DomainEventType type,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "50") int size) {
        return auditService.findAll(type, page, size);
    }
}
