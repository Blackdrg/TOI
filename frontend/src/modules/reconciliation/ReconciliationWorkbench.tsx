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
  const [mfaCode, setMfaCode] = useState('');
  const [showDetails, setShowDetails] = useState(true);
  const [navPerShare, setNavPerShare] = useState<number | null>(null);
  const [threeWayPage, setThreeWayPage] = useState(0);
  const totalAssets = null as number | null;
  const totalLiabilities = null as number | null;
  const sharesOutstanding = null as number | null;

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
    <div className="toi-workbench" data-workspace-theme="recon" data-testid="mfe-reconciliation" style={{ display: 'flex', minHeight: '100%' }}>
      <aside
        aria-label="Reconciliation Icon Rail"
        data-testid="recon-icon-rail"
        style={{
          width: 56,
          minWidth: 56,
          background: 'var(--surface-panel)',
          borderRight: '1px solid var(--border-subtle)',
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          justifyContent: 'space-between',
          padding: '12px 0',
        }}
      >
        <div style={{ display: 'flex', flexDirection: 'column', gap: 14, fontSize: 16 }}>
          <span title="Home">🏠</span>
          <span title="Funds">💼</span>
          <span title="Monitor">📊</span>
          <span title="Workflow">🔁</span>
          <span title="Tools">🛠️</span>
        </div>
        <div
          title={username}
          style={{
            width: 28,
            height: 28,
            borderRadius: '50%',
            background: 'var(--accent-primary)',
            color: '#fff',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            fontSize: 11,
            fontWeight: 700,
          }}
        >
          {(username ?? 'OP').slice(0, 2).toUpperCase()}
        </div>
      </aside>
      <div className="toi-panel" style={{ flex: 1, minWidth: 0 }}>
        <div className="toi-header-bar">
          <span>OPERATIONS TEAM REVIEW | RECONCILIATION · FUND-CORE</span>
          <div style={{ display: 'flex', gap: 6 }}>
            <button type="button" className="fin-btn" onClick={() => setShowDetails((d) => !d)}>
              {showDetails ? 'Hide Details' : 'Show Details'}
            </button>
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
        </div>

        {showDetails && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginBottom: 8 }}>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 8, padding: '8px 10px', background: 'var(--surface-elevated)', borderRadius: 4, fontSize: 11 }}>
              <div><div className="toi-meta-label">Total Assets</div><div className="toi-meta-value fin-tabular">{totalAssets != null ? `$${totalAssets.toLocaleString('en-US', { minimumFractionDigits: 2 })}` : 'No data'}</div></div>
              <div><div className="toi-meta-label">Total Liabilities</div><div className="toi-meta-value fin-tabular">{totalLiabilities != null ? `$${totalLiabilities.toLocaleString('en-US', { minimumFractionDigits: 2 })}` : 'No data'}</div></div>
              <div><div className="toi-meta-label">Shares Outstanding</div><div className="toi-meta-value fin-tabular">{sharesOutstanding != null ? sharesOutstanding.toLocaleString('en-US') : 'No data'}</div></div>
              <div><div className="toi-meta-label">NAV per Share</div><div className="toi-meta-value fin-tabular" data-testid="nav-per-share">{navPerShare != null ? `$${navPerShare.toFixed(2)}` : 'No data'}</div></div>
            </div>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '6px 10px', border: '1px solid var(--border-subtle)', borderRadius: 4, fontSize: 11 }}>
              <span>NAV per share = (Total Assets − Total Liabilities) ÷ Shares Outstanding</span>
              <button
                type="button"
                className="fin-btn"
                onClick={() => {
                  if (totalAssets == null || totalLiabilities == null || !sharesOutstanding) {
                    setStatusMsg('No data: fund assets, liabilities, and shares are not loaded');
                    return;
                  }
                  const computed = (totalAssets - totalLiabilities) / sharesOutstanding;
                  setNavPerShare(computed);
                  setStatusMsg(`NAV recalculated: $${computed.toFixed(2)} / share (${sharesOutstanding.toLocaleString('en-US')} shares)`);
                }}
              >
                Recalculate NAV
              </button>
            </div>
            <div style={{ overflowX: 'auto', border: '1px solid var(--border-subtle)', borderRadius: 4 }}>
              <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: 11 }}>
                <thead>
                  <tr style={{ borderBottom: '1px solid var(--border-subtle)', background: 'var(--surface-panel)', textAlign: 'left' }}>
                    <th style={{ padding: '4px 8px' }}>ID</th>
                    <th style={{ padding: '4px 8px' }}>Source</th>
                    <th style={{ padding: '4px 8px' }}>Type</th>
                    <th style={{ padding: '4px 8px' }}>Transaction Item</th>
                    <th style={{ padding: '4px 8px', textAlign: 'right' }}>Price</th>
                    <th style={{ padding: '4px 8px', textAlign: 'right' }}>Shares</th>
                    <th style={{ padding: '4px 8px' }}>Import Status</th>
                  </tr>
                </thead>
                <tbody>
                  <tr>
                    <td colSpan={7} style={{ padding: '12px 8px', textAlign: 'center', color: 'var(--text-muted)' }}>
                      No data
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        )}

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
        <HighDensityGrid
          rows={rows}
          columns={cols}
          rowHeight={26}
          viewportHeight={190}
          onRowSelect={(row) => setSelectedId(row.id)}
        />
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
        <input
          type="text"
          className="fin-input"
          aria-label="Reconciliation MFA Code"
          placeholder="MFA Code"
          value={mfaCode}
          onChange={(e) => setMfaCode(e.target.value)}
          style={{ width: 96 }}
        />
        <button
          type="button"
          className="toi-btn-approve"
          disabled={!apiClient || !selectedId}
          onClick={async () => {
            if (!apiClient || !selectedId) return;
            try {
              const updated = await apiClient.decideException(selectedId, true, 'Approved via Operations Team Review', mfaCode ? Number(mfaCode) : undefined);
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
              const updated = await apiClient.decideException(selectedId, false, 'Sent back for revision', mfaCode ? Number(mfaCode) : undefined);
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
