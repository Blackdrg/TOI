package com.finops.platform.dataquality;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Immutable storage of every ingested raw file before any parsing or cleaning.
 */
@Entity
@Table(name = "raw_ingest_files")
public class RawIngestFile {

    @Id
    @Column(name = "file_id", nullable = false, updatable = false, length = 64)
    private String fileId;

    @Column(name = "source_name", nullable = false, updatable = false, length = 64)
    private String sourceName;

    @Enumerated(EnumType.STRING)
    @Column(name = "format", nullable = false, updatable = false, length = 16)
    private FileFormat format;

    @Column(name = "file_name", nullable = false, updatable = false, length = 255)
    private String fileName;

    @Column(name = "sha256_hash", nullable = false, updatable = false, length = 64)
    private String sha256Hash;

    @Column(name = "raw_content", nullable = false, updatable = false)
    private byte[] rawContent;

    @Column(name = "record_count", nullable = false, updatable = false)
    private int recordCount;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected RawIngestFile() {
    }

    public RawIngestFile(
            String fileId,
            String sourceName,
            FileFormat format,
            String fileName,
            String sha256Hash,
            byte[] rawContent,
            int recordCount,
            BitemporalTimestamp timestamp) {
        this.fileId = fileId;
        this.sourceName = sourceName;
        this.format = format;
        this.fileName = fileName;
        this.sha256Hash = sha256Hash;
        this.rawContent = rawContent;
        this.recordCount = recordCount;
        this.timestamp = timestamp;
    }

    public String getFileId() {
        return fileId;
    }

    public String getSourceName() {
        return sourceName;
    }

    public FileFormat getFormat() {
        return format;
    }

    public String getFileName() {
        return fileName;
    }

    public String getSha256Hash() {
        return sha256Hash;
    }

    public byte[] getRawContent() {
        return rawContent;
    }

    public int getRecordCount() {
        return recordCount;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
