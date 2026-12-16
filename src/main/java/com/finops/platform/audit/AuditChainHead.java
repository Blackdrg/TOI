package com.finops.platform.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_chain_head")
public class AuditChainHead {

    @Id
    @Column(name = "head_id", nullable = false, updatable = false)
    private Integer headId;

    @Column(name = "last_entry_hash", nullable = false, length = 64)
    private String lastEntryHash;

    protected AuditChainHead() {
    }

    public AuditChainHead(Integer headId, String lastEntryHash) {
        this.headId = headId;
        this.lastEntryHash = lastEntryHash;
    }

    public Integer getHeadId() {
        return headId;
    }

    public String getLastEntryHash() {
        return lastEntryHash;
    }

    public void setLastEntryHash(String lastEntryHash) {
        this.lastEntryHash = lastEntryHash;
    }
}
