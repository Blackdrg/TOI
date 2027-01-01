package com.finops.platform.reconciliation;

import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.ledger.Side;
import com.finops.platform.security.TenantAccessService;
import com.finops.platform.security.UserManagementService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reconciliation")
public class ReconciliationController {

    private final ReconciliationEngineService engineService;
    private final ReconciliationExceptionRepository exceptionRepository;
    private final CashAndPositionReconciliationService statementReconService;
    private final FailRiskModelService failRiskModelService;
    private final TenantAccessService tenantAccessService;
    private final UserManagementService userManagementService;
    private final ThreeFileReconciliationService threeFileService;

    public ReconciliationController(
            ReconciliationEngineService engineService,
            ReconciliationExceptionRepository exceptionRepository,
            CashAndPositionReconciliationService statementReconService,
            FailRiskModelService failRiskModelService,
            TenantAccessService tenantAccessService,
            UserManagementService userManagementService,
            ThreeFileReconciliationService threeFileService) {
        this.engineService = engineService;
        this.exceptionRepository = exceptionRepository;
        this.statementReconService = statementReconService;
        this.failRiskModelService = failRiskModelService;
        this.tenantAccessService = tenantAccessService;
        this.userManagementService = userManagementService;
        this.threeFileService = threeFileService;
    }

    @PostMapping(value = "/import-three-file", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'ADMIN')")
    public ThreeFileReconciliationService.ThreeFileBatchResult importThreeFile(
            @org.springframework.web.bind.annotation.RequestParam("internalLedgerFile") org.springframework.web.multipart.MultipartFile internalLedgerFile,
            @org.springframework.web.bind.annotation.RequestParam("custodianFile") org.springframework.web.multipart.MultipartFile custodianFile,
            @org.springframework.web.bind.annotation.RequestParam("clearingFile") org.springframework.web.multipart.MultipartFile clearingFile,
            @org.springframework.web.bind.annotation.RequestParam(value = "qtyTolerance", required = false) BigDecimal qtyTolerance,
            @org.springframework.web.bind.annotation.RequestParam(value = "priceTolerance", required = false) BigDecimal priceTolerance,
            Principal principal) {
        return threeFileService.importAndReconcile(
                internalLedgerFile, custodianFile, clearingFile, qtyTolerance, priceTolerance, principal.getName());
    }

    @PostMapping("/confirmations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'ADMIN')")
    public ExternalConfirmation ingestConfirmation(
            @Valid @RequestBody IngestConfirmationRequest request, Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.assertCanAccessAccount(actor, request.accountId());
        Instant now = Instant.now();
        return engineService.ingestConfirmation(new ExternalConfirmation(
                UUID.randomUUID().toString(),
                request.externalRef(),
                request.sourceSystem(),
                request.accountId(),
                request.instrumentId(),
                request.counterpartyId(),
                request.side(),
                request.quantity(),
                request.price(),
                request.currency(),
                request.tradeDate(),
                request.settlementDate(),
                request.settlementInstruction(),
                new BitemporalTimestamp(request.eventTime(), now)),
                principal.getName());
    }

    @PostMapping("/run")
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'ADMIN')")
    public ReconciliationEngineService.ReconciliationSummary run(Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        return engineService.runReconciliation(principal.getName());
    }

    @GetMapping("/exceptions/open")
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<ReconciliationException> openExceptions(Principal principal) {
        var user = tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        if ("ALL".equalsIgnoreCase(user.getTenantId())) {
            return exceptionRepository.findByStatusOrderBySlaDeadlineAsc(ExceptionStatus.OPEN);
        }
        return exceptionRepository.findByTenantIdAndStatusOrderBySlaDeadlineAsc(
                user.getTenantId(), ExceptionStatus.OPEN);
    }

    @PostMapping("/exceptions/{exceptionId}/decide")
    @PreAuthorize("hasAnyRole('OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public ReconciliationException decideException(
            @PathVariable String exceptionId,
            @Valid @RequestBody DecideExceptionRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-MFA-Code", required = false) Integer mfaCode,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        userManagementService.assertMfaVerified(actor, mfaCode);
        return engineService.decideException(exceptionId, request.approve(), actor, request.note());
    }

    @PostMapping("/positions/reconcile")
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'ADMIN')")
    public CashAndPositionReconciliationService.StatementReconResult reconcilePositions(
            @RequestBody PositionReconRequest request, Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.assertCanAccessAccount(actor, request.accountId());
        return statementReconService.reconcilePositions(
                request.accountId(), request.asOf(), request.externalPositions(), actor);
    }

    @PostMapping("/cash/reconcile")
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'ADMIN')")
    public CashAndPositionReconciliationService.StatementReconResult reconcileCash(
            @Valid @RequestBody CashReconRequest request, Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.assertCanAccessAccount(actor, request.accountId());
        return statementReconService.reconcileCash(
                request.accountId(), request.valueDate(), request.externalCash(), actor);
    }

    @PostMapping("/fail-model/train")
    @PreAuthorize("hasAnyRole('OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public FailRiskModelVersion trainFailModel(@RequestBody TrainFailModelRequest request, Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        return failRiskModelService.trainAndPersistFromCsv(
                request.csvDataset(), request.learningRate(), request.epochs(), actor);
    }

    public record IngestConfirmationRequest(
            @NotBlank String externalRef,
            @NotBlank String sourceSystem,
            @NotBlank String accountId,
            @NotBlank String instrumentId,
            @NotBlank String counterpartyId,
            @NotNull Side side,
            @NotNull BigDecimal quantity,
            @NotNull BigDecimal price,
            @NotBlank String currency,
            @NotNull LocalDate tradeDate,
            @NotNull LocalDate settlementDate,
            @NotBlank String settlementInstruction,
            @NotNull Instant eventTime) {
    }

    public record DecideExceptionRequest(
            boolean approve,
            @NotBlank String note) {
    }

    public record PositionReconRequest(
            @NotBlank String accountId,
            @NotNull Instant asOf,
            @NotNull List<CashAndPositionReconciliationService.ExternalPositionLine> externalPositions) {
    }

    public record CashReconRequest(
            @NotBlank String accountId,
            @NotNull LocalDate valueDate,
            @NotNull List<CashAndPositionReconciliationService.ExternalCashLine> externalCash) {
    }

    public record TrainFailModelRequest(
            @NotBlank String csvDataset,
            double learningRate,
            int epochs) {
    }
}
