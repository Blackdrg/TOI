import React, { useEffect, useState } from 'react';
import { FinOpsApiClient, type ReconException } from '../../api/client';
import { HighDensityGrid, type GridColumn } from '../../design-system';
import '../modules.css';

interface Props {
  apiClient: FinOpsApiClient | null;
  username?: string;
}

const STEPS = [
  'Select Fund / Scope',
  'Sync External Data',
  'Exception Handling',
  'Operations Team Review',
  'Approved and Reconciled',
];

export const ReconciliationWorkbench: React.FC<Props> = ({ apiClient, username }) => {
  const [exceptions, setExceptions] = useState<ReconException[]>([]);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const loadExceptions = async () => {
    if (!apiClient) return;
    setLoading(true);
    try {
      const rows = await apiClient.getOpenExceptions();
      setExceptions(rows);
      if (rows.length > 0 && !selectedId) setSelectedId(rows[0].exceptionId);
    } catch (err) {
      setStatusMsg(err instanceof Error ? err.message : 'Failed to load exceptions');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadExceptions();
  }, [apiClient]);

  const rows = exceptions.map((r) => ({
    id: r.exceptionId,
    breakType: r.breakType,
    owner: r.owner,
    failProb: `${(r.failProbability * 100).toFixed(1)}%`,
    penalty: `$${r.estimatedPenalty.toLocaleString()}`,
    status: r.status,
  }));

  const cols: GridColumn<(typeof rows)[0]>[] = [
    { key: 'id', label: 'ID' },
    { key: 'breakType', label: 'BREAK TYPE' },
    { key: 'owner', label: 'OWNER' },
    { key: 'failProb', label: 'FAIL PROB' },
    { key: 'penalty', label: 'EST. PENALTY' },
    { key: 'status', label: 'STATUS' },
  ];

  const activeStep = exceptions.length === 0 && apiClient ? 4 : 3;

  return (
    <div className="toi-workbench" data-testid="mfe-reconciliation">
      <div className="toi-panel">
        <div className="toi-header-bar">
          <span>OPERATIONS TEAM REVIEW | RECONCILIATION</span>
          <button
            type="button"
            className="fin-btn"
            disabled={!apiClient || loading}
            onClick={async () => {
              if (!apiClient) return;
              try {
                const res = await apiClient.runReconciliation();
                setStatusMsg(`Batch run complete: ${JSON.stringify(res)}`);
                await loadExceptions();
              } catch (err) {
                setStatusMsg(err instanceof Error ? err.message : 'Reconciliation run failed');
              }
            }}
          >
            {loading ? 'Running...' : 'Run Reconciliation'}
          </button>
        </div>

        <div className="toi-meta-strip">
          <div>
            <div className="toi-meta-label">Processed By</div>
            <div className="toi-meta-value">{username ?? 'Unauthenticated'}</div>
          </div>
          <div>
            <div className="toi-meta-label">Open Exceptions</div>
            <div className="toi-meta-value">{exceptions.length}</div>
          </div>
          <div>
            <div className="toi-meta-label">Selected ID</div>
            <div className="toi-meta-value">{selectedId ?? '—'}</div>
          </div>
          <div>
            <div className="toi-meta-label">Workflow Stage</div>
            <div className="toi-meta-value">{STEPS[activeStep]}</div>
          </div>
        </div>

        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to manage reconciliation exceptions</div>}
        {statusMsg && <div className="fin-mfe-kpis"><span>{statusMsg}</span></div>}
        <HighDensityGrid rows={rows} columns={cols} rowHeight={26} viewportHeight={190} />
      </div>

      <div className="toi-panel">
        <div className="toi-header-bar">
          <span>WORKFLOW STEPPER</span>
        </div>
        <div className="toi-stepper">
          {STEPS.map((label, idx) => {
            const cls = idx < activeStep ? 'done' : idx === activeStep ? 'active' : '';
            return (
              <div key={label} className={`toi-step ${cls}`}>
                <span className="toi-step-dot">{idx < activeStep ? '✓' : idx + 1}</span>
                <span>{label}</span>
              </div>
            );
          })}
        </div>
        <button
          type="button"
          className="toi-btn-approve"
          disabled={!apiClient || !selectedId}
          onClick={async () => {
            if (!apiClient || !selectedId) return;
            try {
              const updated = await apiClient.decideException(selectedId, true, 'Approved via Operations Team Review');
              setStatusMsg(`Approved ${updated.exceptionId} -> ${updated.status}`);
              await loadExceptions();
            } catch (err) {
              setStatusMsg(err instanceof Error ? err.message : 'Approval failed');
            }
          }}
        >
          ✓ APPROVE &amp; RECONCILE
        </button>
        <button
          type="button"
          className="toi-btn-revise"
          disabled={!apiClient || !selectedId}
          onClick={async () => {
            if (!apiClient || !selectedId) return;
            try {
              const updated = await apiClient.decideException(selectedId, false, 'Sent back for revision');
              setStatusMsg(`Returned ${updated.exceptionId} -> ${updated.status}`);
              await loadExceptions();
            } catch (err) {
              setStatusMsg(err instanceof Error ? err.message : 'Revision request failed');
            }
          }}
        >
          SEND BACK FOR REVISION
        </button>
      </div>
    </div>
  );
};
