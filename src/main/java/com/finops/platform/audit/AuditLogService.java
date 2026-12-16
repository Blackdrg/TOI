package com.finops.platform.audit;

import com.finops.platform.common.BitemporalTimestamp;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Append-only, SHA-256 hash-chained audit log. Any post-hoc modification breaks the hash chain.
 */
@Service
public class AuditLogService {

    public static final String GENESIS_HASH = "0000000000000000000000000000000000000000000000000000000000000000";

    private final AuditEventRepository repository;
    private final AuditChainHeadRepository chainHeadRepository;

    public AuditLogService(AuditEventRepository repository, AuditChainHeadRepository chainHeadRepository) {
        this.repository = repository;
        this.chainHeadRepository = chainHeadRepository;
    }

    @Transactional
    public AuditEvent record(
            String actor,
            String action,
            String entityType,
            String entityId,
            String canonicalPayload,
            Instant eventTime) {
        AuditChainHead head = chainHeadRepository.findHeadForUpdate()
                .orElseGet(() -> chainHeadRepository.save(new AuditChainHead(1, GENESIS_HASH)));

        Instant normalizedEventTime = eventTime.truncatedTo(ChronoUnit.MICROS);
        Instant recordedTime = Instant.now().truncatedTo(ChronoUnit.MICROS);
        String eventId = UUID.randomUUID().toString();
        String payloadHash = sha256(canonicalPayload == null ? "" : canonicalPayload);
        String previousHash = head.getLastEntryHash();

        String entryHash = computeEntryHash(
                eventId, previousHash, actor, action, entityType, entityId, payloadHash, normalizedEventTime, recordedTime);

        AuditEvent event = new AuditEvent(
                eventId,
                actor,
                action,
                entityType,
                entityId,
                payloadHash,
                previousHash,
                entryHash,
                new BitemporalTimestamp(normalizedEventTime, recordedTime));
        AuditEvent saved = repository.save(event);
        head.setLastEntryHash(entryHash);
        chainHeadRepository.save(head);
        return saved;
    }

    @Transactional(readOnly = true)
    public ChainVerificationResult verifyChain() {
        List<AuditEvent> events = repository.findAllByOrderBySeqNoAsc();
        String expectedPrev = GENESIS_HASH;
        for (AuditEvent event : events) {
            if (!expectedPrev.equals(event.getPreviousHash())) {
                return new ChainVerificationResult(false, events.size(), event.getSeqNo(), "Previous hash mismatch");
            }
            String recomputed = computeEntryHash(
                    event.getEventId(),
                    event.getPreviousHash(),
                    event.getActor(),
                    event.getAction(),
                    event.getEntityType(),
                    event.getEntityId(),
                    event.getPayloadHash(),
                    event.getTimestamp().getEventTime(),
                    event.getTimestamp().getRecordedTime());
            if (!recomputed.equals(event.getEntryHash())) {
                return new ChainVerificationResult(false, events.size(), event.getSeqNo(), "Entry hash mismatch");
            }
            expectedPrev = event.getEntryHash();
        }
        return new ChainVerificationResult(true, events.size(), null, "OK");
    }

    @Transactional(readOnly = true)
    public List<AuditEvent> listAll() {
        return repository.findAllByOrderBySeqNoAsc();
    }

    public static String computeEntryHash(
            String eventId,
            String previousHash,
            String actor,
            String action,
            String entityType,
            String entityId,
            String payloadHash,
            Instant eventTime,
            Instant recordedTime) {
        String preimage = String.join("|",
                eventId,
                previousHash,
                actor,
                action,
                entityType,
                entityId,
                payloadHash,
                eventTime.truncatedTo(ChronoUnit.MICROS).toString(),
                recordedTime.truncatedTo(ChronoUnit.MICROS).toString());
        return sha256(preimage);
    }

    public static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public record ChainVerificationResult(boolean valid, int totalEvents, Long failedSeqNo, String message) {
    }
}
