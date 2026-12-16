package com.finops.platform.referencedata;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "name", nullable = false, updatable = false, length = 128)
    private String name;

    @Column(name = "base_currency", nullable = false, updatable = false, length = 3)
    private String baseCurrency;

    @Column(name = "tenant_id", nullable = false, updatable = false, length = 64)
    private String tenantId;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected Account() {
    }

    public Account(String accountId, String name, String baseCurrency, String tenantId, BitemporalTimestamp timestamp) {
        this.accountId = accountId;
        this.name = name;
        this.baseCurrency = baseCurrency;
        this.tenantId = tenantId;
        this.timestamp = timestamp;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getName() {
        return name;
    }

    public String getBaseCurrency() {
        return baseCurrency;
    }

    public String getTenantId() {
        return tenantId;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
