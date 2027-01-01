package com.finops.platform.audit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

/**
 * Cryptographic SHA-256 hash-chaining service for immutable audit log records (Phase 4).
 */
@Service
public class AuditLogHashChainService {

    public String computeRecordHash(String previousHash, String actor, String action, String entityId, String timestampIso) {
        String payload = String.join("|",
                previousHash != null ? previousHash : "GENESIS",
                actor,
                action,
                entityId,
                timestampIso);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
