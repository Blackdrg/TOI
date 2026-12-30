import { useEffect, useState } from 'react';
import type { DataConflict, FinOpsApiClient } from '../../api/client';

export interface DataQualityWorkspaceProps {
  apiClient: FinOpsApiClient | null;
}

export function DataQualityWorkspace({ apiClient }: DataQualityWorkspaceProps) {
  const [conflicts, setConflicts] = useState<DataConflict[]>([]);
  const [statusMsg, setStatusMsg] = useState('');

  const loadConflicts = async () => {
    if (!apiClient) return;
    try {
      const list = await apiClient.getOpenConflicts();
      setConflicts(Array.isArray(list) ? list : []);
    } catch (err) {
      setStatusMsg(err instanceof Error ? err.message : 'Failed to load conflicts');
    }
  };

  useEffect(() => {
    void loadConflicts();
  }, [apiClient]);

  return (
    <div className="fin-mfe-body" data-testid="mfe-dataquality">
      <div className="fin-order-row">
        <h4>Data Quality &amp; Conflict Resolution ({conflicts.length})</h4>
        <button type="button" className="fin-btn" disabled={!apiClient} onClick={() => void loadConflicts()}>
          Refresh
        </button>
      </div>
      {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to manage data quality conflicts</div>}
      {statusMsg && <div className="fin-mfe-kpis"><span>{statusMsg}</span></div>}
      {conflicts.length > 0 ? (
        <div className="fin-mfe-kpis" style={{ flexDirection: 'column', alignItems: 'stretch', gap: 6 }}>
          {conflicts.map((c) => (
            <div key={c.conflictId} className="fin-order-row" style={{ justifyContent: 'space-between' }}>
              <span className="fin-tabular">{c.conflictId} · {c.entityType}:{c.entityId} · {c.fieldName} · {c.status}</span>
              <button
                type="button"
                className="fin-btn fin-btn-buy"
                disabled={!apiClient}
                onClick={async () => {
                  if (!apiClient) return;
                  const chosenSource = c.chosenSource ?? 'PRIMARY';
                  const chosenValue = c.chosenValue ?? 'ACCEPTED';
                  await apiClient.resolveConflict(c.conflictId, chosenSource, chosenValue, 'Resolved in terminal');
                  setConflicts((prev) => prev.filter((x) => x.conflictId !== c.conflictId));
                  setStatusMsg(`Resolved conflict ${c.conflictId} using ${chosenSource}`);
                }}
              >
                Resolve ({c.chosenSource ?? 'PRIMARY'})
              </button>
            </div>
          ))}
        </div>
      ) : (
        <div className="fin-mfe-kpis"><span>No open data quality conflicts.</span></div>
      )}
    </div>
  );
}
