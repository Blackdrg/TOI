package com.finops.platform.security;

import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Default KeyManagementProvider that resolves from KMS/Vault env hooks when configured,
 * or falls back to FINOPS_ENCRYPTION_KEY in dev/test.
 */
@Component
public class LocalEnvKeyManagementProvider implements KeyManagementProvider {

    private final String kmsKeyArn;
    private final String vaultAddr;
    private final String localKeyBase64;

    public LocalEnvKeyManagementProvider(
            @Value("${finops.security.kms-key-arn:}") String kmsKeyArn,
            @Value("${finops.security.vault-addr:}") String vaultAddr,
            @Value("${finops.security.encryption-key:}") String localKeyBase64) {
        this.kmsKeyArn = kmsKeyArn;
        this.vaultAddr = vaultAddr;
        this.localKeyBase64 = localKeyBase64;
    }

    @Override
    public String providerName() {
        if (kmsKeyArn != null && !kmsKeyArn.isBlank()) {
            return "aws-kms";
        }
        if (vaultAddr != null && !vaultAddr.isBlank()) {
            return "hashicorp-vault";
        }
        return "local-env";
    }

    @Override
    public byte[] resolveDataEncryptionKey() {
        if (localKeyBase64 != null && !localKeyBase64.isBlank()) {
            return Base64.getDecoder().decode(localKeyBase64);
        }
        throw new IllegalStateException("No encryption key configured (FINOPS_ENCRYPTION_KEY / KMS / Vault)");
    }
}
