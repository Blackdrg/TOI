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
  const [navPerShare, setNavPerShare] = useState(33.5);
  const [threeWayPage, setThreeWayPage] = useState(0);
  const totalAssets = 3_984_000;
  const totalLiabilities = 634_000;
  const sharesOutstanding = 100_000;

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
              <div><div className="toi-meta-label">Total Assets</div><div className="toi-meta-value fin-tabular">${totalAssets.toLocaleString('en-US', { minimumFractionDigits: 2 })}</div></div>
              <div><div className="toi-meta-label">Total Liabilities</div><div className="toi-meta-value fin-tabular">${totalLiabilities.toLocaleString('en-US', { minimumFractionDigits: 2 })}</div></div>
              <div><div className="toi-meta-label">Shares Outstanding</div><div className="toi-meta-value fin-tabular">{sharesOutstanding.toLocaleString('en-US')}</div></div>
              <div><div className="toi-meta-label">NAV per Share</div><div className="toi-meta-value fin-tabular" data-testid="nav-per-share">${navPerShare.toFixed(2)}</div></div>
            </div>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '6px 10px', border: '1px solid var(--border-subtle)', borderRadius: 4, fontSize: 11 }}>
              <span>NAV per share = (Total Assets − Total Liabilities) ÷ Shares Outstanding</span>
              <button
                type="button"
                className="fin-btn"
                onClick={() => {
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
                  {[
                    { id: 'TXN-001', src: 'Admin System', item: 'AAPL - Apple Inc', price: '$150,000.00', shares: '750', status: 'Valid — No issues found' },
                    { id: 'TXN-001', src: 'Custodian', item: 'AAPL - Apple Inc', price: '$150,000.00', shares: '750', status: 'Valid — No issues found' },
                    { id: 'TXN-001', src: 'Internal Ledger', item: 'AAPL - Apple Inc', price: '$150,000.00', shares: '750', status: 'Valid — No issues found' },
                  ].map((row, idx) => (
                    <tr key={`${row.id}-${idx}`} style={{ borderBottom: '1px solid var(--fin-border-subtle)' }}>
                      <td className="fin-tabular" style={{ padding: '4px 8px' }}>{row.id}</td>
                      <td style={{ padding: '4px 8px' }}>{row.src}</td>
                      <td style={{ padding: '4px 8px' }}>Asset</td>
                      <td style={{ padding: '4px 8px' }}>{row.item}</td>
                      <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>{row.price}</td>
                      <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>{row.shares}</td>
                      <td style={{ padding: '4px 8px', color: 'var(--status-positive)' }}>{row.status}</td>
                    </tr>
                  ))}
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
