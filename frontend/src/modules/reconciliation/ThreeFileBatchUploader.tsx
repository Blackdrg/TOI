import React, { useState } from 'react';

interface ThreeFileBreak {
  batchId: string;
  tradeRef: string;
  breakType: string;
  detail: string;
  internalQty: number | null;
  custodianQty: number | null;
  clearingQty: number | null;
}

interface ThreeFileBatchResult {
  batchId: string;
  totalRecords: number;
  matchedCount: number;
  breakCount: number;
  breaks: ThreeFileBreak[];
}

export const ThreeFileBatchUploader: React.FC<{ onComplete?: (result: ThreeFileBatchResult) => void }> = ({
  onComplete,
}) => {
  const [internalFile, setInternalFile] = useState<File | null>(null);
  const [custodianFile, setCustodianFile] = useState<File | null>(null);
  const [clearingFile, setClearingFile] = useState<File | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<ThreeFileBatchResult | null>(null);

  const handleUpload = async () => {
    if (!internalFile || !custodianFile || !clearingFile) {
      setError('Please select all 3 CSV files (Internal Ledger, Custodian, Clearing).');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const formData = new FormData();
      formData.append('internalLedgerFile', internalFile);
      formData.append('custodianFile', custodianFile);
      formData.append('clearingFile', clearingFile);

      const res = await fetch('/api/v1/reconciliation/import-three-file', {
        method: 'POST',
        body: formData,
        credentials: 'include',
      });
      if (!res.ok) {
        throw new Error(`Upload failed (${res.status})`);
      }
      const data = (await res.json()) as ThreeFileBatchResult;
      setResult(data);
      onComplete?.(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : '3-file upload failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      data-testid="three-file-batch-uploader"
      style={{
        padding: 12,
        background: 'var(--surface-panel)',
        border: '1px solid var(--border-subtle)',
        borderRadius: 6,
        display: 'grid',
        gap: 8,
      }}
    >
      <div style={{ fontWeight: 600, fontSize: 13 }}>3-File Reconciliation Batch Uploader (WP-06)</div>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: 12, alignItems: 'center' }}>
        <label style={{ fontSize: 11 }}>
          Internal Ledger CSV
          <input type="file" accept=".csv" aria-label="Internal Ledger CSV" onChange={(e) => setInternalFile(e.target.files?.[0] ?? null)} />
        </label>
        <label style={{ fontSize: 11 }}>
          Custodian CSV
          <input type="file" accept=".csv" aria-label="Custodian CSV" onChange={(e) => setCustodianFile(e.target.files?.[0] ?? null)} />
        </label>
        <label style={{ fontSize: 11 }}>
          Clearing CSV
          <input type="file" accept=".csv" aria-label="Clearing CSV" onChange={(e) => setClearingFile(e.target.files?.[0] ?? null)} />
        </label>
        <button type="button" className="fin-btn fin-btn-primary" disabled={loading} onClick={handleUpload}>
          {loading ? 'Reconciling...' : 'Run 3-File Batch'}
        </button>
      </div>
      {error && <div style={{ color: '#ef4444', fontSize: 12 }}>{error}</div>}
      {result && (
        <div style={{ fontSize: 12, fontFamily: 'var(--font-mono)' }}>
          Batch {result.batchId}: {result.totalRecords} total | {result.matchedCount} matched | {result.breakCount} breaks
        </div>
      )}
    </div>
  );
};
