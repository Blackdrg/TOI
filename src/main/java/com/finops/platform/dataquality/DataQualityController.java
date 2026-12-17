package com.finops.platform.dataquality;

import com.finops.platform.security.TenantAccessService;
import com.finops.platform.security.UserManagementService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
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
@RequestMapping("/api/v1/data-quality")
public class DataQualityController {

    private final DataCleaningService cleaningService;
    private final CleanedPriceRepository cleanedPriceRepository;
    private final DataConflictRepository conflictRepository;
    private final com.finops.platform.connectors.SftpConnectorService sftpConnectorService;
    private final TenantAccessService tenantAccessService;
    private final UserManagementService userManagementService;

    public DataQualityController(
            DataCleaningService cleaningService,
            CleanedPriceRepository cleanedPriceRepository,
            DataConflictRepository conflictRepository,
            com.finops.platform.connectors.SftpConnectorService sftpConnectorService,
            TenantAccessService tenantAccessService,
            UserManagementService userManagementService) {
        this.cleaningService = cleaningService;
        this.cleanedPriceRepository = cleanedPriceRepository;
        this.conflictRepository = conflictRepository;
        this.sftpConnectorService = sftpConnectorService;
        this.tenantAccessService = tenantAccessService;
        this.userManagementService = userManagementService;
    }

    @PostMapping("/ingest-sftp")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'ADMIN')")
    public DataCleaningService.IngestResult ingestFromSftp(
            @Valid @RequestBody SftpIngestRequest request, Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        byte[] raw = sftpConnectorService.downloadFile(request.remotePath());
        return cleaningService.ingestPriceFile(
                request.sourceName(), request.format(), request.remotePath(), raw, null, actor);
    }

    private static final int MAX_INGEST_BYTES = 2 * 1024 * 1024;

    @PostMapping("/ingest")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'ADMIN')")
    public DataCleaningService.IngestResult ingest(@Valid @RequestBody IngestFileRequest request, Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        byte[] bytes = request.content().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_INGEST_BYTES) {
            throw new IllegalArgumentException("Ingest payload exceeds 2 MB limit");
        }
        return cleaningService.ingestPriceFile(
                request.sourceName(),
                request.format(),
                request.fileName(),
                bytes,
                null,
                actor);
    }

    @GetMapping("/prices/{instrumentId}")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<CleanedPrice> getCleanedPrices(@PathVariable String instrumentId, Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        return cleanedPriceRepository.findByInstrumentIdOrderByTimestampEventTimeAsc(instrumentId);
    }

    @GetMapping("/conflicts/open")
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<DataConflict> listOpenConflicts(Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        return conflictRepository.findByStatusOrderByTimestampRecordedTimeAsc(ConflictStatus.OPEN);
    }

    @PostMapping("/conflicts/{conflictId}/resolve")
    @PreAuthorize("hasAnyRole('OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public DataConflict resolveConflict(
            @PathVariable String conflictId,
            @Valid @RequestBody ResolveConflictRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-MFA-Code", required = false) Integer mfaCode,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        userManagementService.assertMfaVerified(actor, mfaCode);
        return cleaningService.resolveConflict(
                conflictId,
                actor,
                request.chosenSource(),
                request.chosenValue(),
                request.note());
    }

    @PostMapping("/identifiers/symbol-change")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'ADMIN')")
    public InstrumentIdentifier symbolChange(
            @Valid @RequestBody SymbolChangeRequest request,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        return cleaningService.applySymbolChange(
                request.instrumentId(),
                request.idType(),
                request.oldValue(),
                request.newValue(),
                request.effectiveDate(),
                actor);
    }

    public record IngestFileRequest(
            @NotBlank String sourceName,
            @NotNull FileFormat format,
            @NotBlank String fileName,
            @NotBlank String content) {
    }

    public record ResolveConflictRequest(
            @NotBlank String chosenSource,
            @NotBlank String chosenValue,
            @NotBlank String note) {
    }

    public record SymbolChangeRequest(
            @NotBlank String instrumentId,
            @NotBlank String idType,
            @NotBlank String oldValue,
            @NotBlank String newValue,
            @NotNull java.time.LocalDate effectiveDate) {
    }

    public record SftpIngestRequest(
            @NotBlank String sourceName,
            @NotNull FileFormat format,
            @NotBlank String remotePath) {
    }
}
