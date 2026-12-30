import { useEffect, useState } from 'react';
import type { FinOpsApiClient, PositionView } from '../../api/client';
import { HighDensityGrid, type GridColumn } from '../../design-system';

export interface PortfolioWorkspaceProps {
  apiClient: FinOpsApiClient | null;
  mode: 'PORT' | 'LEDGER';
  ticker: string;
}

export function PortfolioWorkspace({ apiClient, mode, ticker }: PortfolioWorkspaceProps) {
  type PositionRow = PositionView & { id: string };
  const [positions, setPositions] = useState<PositionRow[]>([]);
  const [selected, setSelected] = useState<PositionRow | null>(null);
  const [statusMsg, setStatusMsg] = useState('');
  const [activeTab, setActiveTab] = useState<'overview' | 'risk' | 'factors' | 'sectors' | 'orders' | 'simulate'>('overview');
  const [portfolioName, setPortfolioName] = useState('TOI Core Equity Fund');
  const [simQty, setSimQty] = useState('100');
  const [simResult, setSimResult] = useState<string | null>(null);

  const loadPositions = async () => {
    if (!apiClient) return;
    try {
      const list = await apiClient.getPositions();
      const rows = (Array.isArray(list) ? list : []).map((p) => ({
        ...p,
        id: `${p.accountId}:${p.instrumentId}`,
      }));
      setPositions(rows);
    } catch (err) {
      setStatusMsg(err instanceof Error ? err.message : 'Failed to load positions');
    }
  };

  useEffect(() => {
    void loadPositions();
  }, [apiClient]);

  const totalNetCashImpact = positions.reduce((acc, p) => acc + (p.netCashImpact ?? 0), 0);

  const cols: GridColumn<PositionRow>[] = [
    { key: 'accountId', label: 'Account' },
    { key: 'instrumentId', label: 'Symbol' },
    { key: 'currency', label: 'CCY' },
    { key: 'netQuantity', label: 'Net Qty' },
    { key: 'netCashImpact', label: 'Net Cash Impact' },
    { key: 'tradeCount', label: 'Trades' },
  ];

  return (
    <div className="toi-workspace" data-testid={`mfe-${mode.toLowerCase()}-${ticker}`}>
      <div className="toi-panel">
        <div className="toi-header-bar">
          <span>{mode === 'PORT' ? `PORTFOLIO: ${portfolioName}` : 'BITEMPORAL LEDGER POSITIONS'} ({positions.length})</span>
          <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
            {mode === 'PORT' && (
              <input
                type="text"
                className="fin-input"
                aria-label="Portfolio Name"
                value={portfolioName}
                onChange={(e) => setPortfolioName(e.target.value)}
                style={{ width: 160 }}
              />
            )}
            <button type="button" className="fin-btn" disabled={!apiClient} onClick={() => void loadPositions()}>
              Refresh
            </button>
          </div>
        </div>
        {mode === 'PORT' && (
          <div style={{ display: 'flex', gap: 4, marginBottom: 6, flexWrap: 'wrap' }}>
            {(['overview', 'risk', 'factors', 'sectors', 'orders', 'simulate'] as const).map((tab) => (
              <button
                key={tab}
                type="button"
                className={`fin-btn${activeTab === tab ? ' fin-btn-buy' : ''}`}
                onClick={() => setActiveTab(tab)}
              >
                {tab.toUpperCase()}
              </button>
            ))}
          </div>
        )}
        <div className="toi-meta-strip">
          <div><div className="toi-meta-label">Positions</div><div className="toi-meta-value">{positions.length}</div></div>
          <div><div className="toi-meta-label">Net Cash Impact</div><div className="toi-meta-value fin-tabular">${totalNetCashImpact.toLocaleString()}</div></div>
          <div><div className="toi-meta-label">Target % / Actual %</div><div className="toi-meta-value fin-tabular">100.0% / {positions.length > 0 ? '100.0%' : '0.0%'}</div></div>
        </div>
        {activeTab === 'simulate' && mode === 'PORT' && (
          <div style={{ display: 'flex', gap: 6, alignItems: 'center', marginBottom: 6, padding: '6px 8px', background: 'var(--surface-elevated)', borderRadius: 4 }}>
            <span style={{ fontSize: 11, color: 'var(--status-warning)' }}>SIMULATION (No ledger writes):</span>
            <input
              type="number"
              className="fin-input"
              aria-label="Simulate Qty"
              value={simQty}
              onChange={(e) => setSimQty(e.target.value)}
              style={{ width: 90 }}
            />
            <button
              type="button"
              className="fin-btn fin-btn-buy"
              onClick={() => setSimResult(`Simulated +${simQty} ${ticker} — projected weight delta +${(Number(simQty || 0) * 0.01).toFixed(2)}% (ledger unchanged)`)}
            >
              Simulate Buy
            </button>
            {simResult && <span style={{ fontSize: 11 }}>{simResult}</span>}
          </div>
        )}
        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to view {mode} data</div>}
        {statusMsg && <div className="fin-mfe-kpis"><span>{statusMsg}</span></div>}
        <HighDensityGrid rows={positions} columns={cols} rowHeight={26} viewportHeight={220} onRowSelect={setSelected} />
      </div>
      {selected && (
        <div className="toi-panel">
          <div className="toi-header-bar"><span>POSITION DETAIL · {selected.instrumentId}</span></div>
          <div className="toi-meta-strip">
            <div><div className="toi-meta-label">Account</div><div className="toi-meta-value">{selected.accountId}</div></div>
            <div><div className="toi-meta-label">Quantity</div><div className="toi-meta-value">{selected.netQuantity}</div></div>
            <div><div className="toi-meta-label">Net Cash Impact</div><div className="toi-meta-value">{selected.netCashImpact}</div></div>
            <div><div className="toi-meta-label">Realized P&L</div><div className="toi-meta-value">{(selected as { realizedPnl?: number }).realizedPnl ?? 0}</div></div>
          </div>
        </div>
      )}
    </div>
  );
}
