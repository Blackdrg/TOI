package com.finops.platform.security;

/**
 * Pluggable KMS / HSM key management abstraction for encryption and signing keys.
 * Supports AWS KMS / HashiCorp Vault in production and local environment fallback in dev/test.
 */
public interface KeyManagementProvider {

    String providerName();

    byte[] resolveDataEncryptionKey();
}
