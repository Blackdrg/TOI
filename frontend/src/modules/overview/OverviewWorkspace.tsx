import { useEffect, useState } from 'react';
import type { FinOpsApiClient } from '../../api/client';
import { KillSwitchBadge, Pill } from '../../design-system';

interface PositionRow {
  accountId: string;
  instrumentId: string;
  netQuantity: number;
  netCashImpact: number;
}

export interface OverviewWorkspaceProps {
  apiClient: FinOpsApiClient | null;
  connectionState: string;
  killSwitchActive: boolean;
}

type WidgetId = 'pnl' | 'volume' | 'top5' | 'alerts' | 'recon';

const ALL_WIDGETS: Array<{ id: WidgetId; label: string }> = [
  { id: 'pnl', label: 'Intraday P&L Progression' },
  { id: 'volume', label: 'Volume Split (Dark vs Lit)' },
  { id: 'top5', label: 'Top 5 Positions' },
  { id: 'alerts', label: 'System Alerts Feed' },
  { id: 'recon', label: 'Reconciliation Status' },
];

export function OverviewWorkspace({ apiClient, connectionState, killSwitchActive }: OverviewWorkspaceProps) {
  const [ordersCount, setOrdersCount] = useState<number>(0);
  const [positions, setPositions] = useState<PositionRow[]>([]);
  const [exceptionsCount, setExceptionsCount] = useState<number>(0);
  const [editMode, setEditMode] = useState(false);
  const [utcNow, setUtcNow] = useState(() => new Date().toISOString().slice(11, 19) + ' UTC');
  const [activeWidgets, setActiveWidgets] = useState<WidgetId[]>(() => {
    try {
      const saved = localStorage.getItem('toi_overview_widgets');
      return saved ? (JSON.parse(saved) as WidgetId[]) : ['pnl', 'volume', 'top5', 'alerts', 'recon'];
    } catch {
      return ['pnl', 'volume', 'top5', 'alerts', 'recon'];
    }
  });

  useEffect(() => {
    const t = setInterval(() => {
      setUtcNow(new Date().toISOString().slice(11, 19) + ' UTC');
    }, 1000);
    return () => clearInterval(t);
  }, []);

  useEffect(() => {
    if (!apiClient) return;
    void apiClient.getOrders().then((o) => setOrdersCount(Array.isArray(o) ? o.length : 0)).catch(() => {});
    void apiClient.getPositions().then((p) => setPositions(Array.isArray(p) ? p : [])).catch(() => {});
    void apiClient.getOpenExceptions().then((e) => setExceptionsCount(Array.isArray(e) ? e.length : 0)).catch(() => {});
  }, [apiClient]);

  const toggleWidget = (id: WidgetId) => {
    setActiveWidgets((prev) => {
      const next = prev.includes(id) ? prev.filter((w) => w !== id) : [...prev, id];
      try {
        localStorage.setItem('toi_overview_widgets', JSON.stringify(next));
      } catch {
        // ignore storage errors
      }
      return next;
    });
  };

  const grossExposure = positions.reduce((sum, p) => {
    const ext = p as unknown as { marketValue?: number };
    return sum + Math.abs(ext.marketValue ?? p.netCashImpact ?? 0);
  }, 0);

  return (
    <div className="fin-mfe-body" data-workspace-theme="overview" data-testid="mfe-overview">
      <div className="fin-order-row" style={{ justifyContent: 'space-between' }}>
        <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
          <h4 style={{ margin: 0 }}>Institutional Operations Overview</h4>
          <span className="fin-tabular" style={{ fontSize: 11, color: 'var(--text-secondary)' }}>{utcNow}</span>
        </div>
        <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
          <button type="button" className="fin-btn" onClick={() => setEditMode((e) => !e)}>
            {editMode ? 'Done Editing' : 'Edit Widgets'}
          </button>
          <KillSwitchBadge active={killSwitchActive} />
        </div>
      </div>

      {editMode && (
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', padding: '6px 0' }}>
          {ALL_WIDGETS.map((w) => {
            const on = activeWidgets.includes(w.id);
            return (
              <button
                key={w.id}
                type="button"
                className={`fin-btn${on ? ' fin-btn-buy' : ''}`}
                onClick={() => toggleWidget(w.id)}
              >
                {on ? '✓ ' : '+ '}
                {w.label}
              </button>
            );
          })}
        </div>
      )}

      <div className="toi-meta-strip">
        <div><div className="toi-meta-label">Stream</div><div className="toi-meta-value">{connectionState}</div></div>
        <div><div className="toi-meta-label">Gross Exposure</div><div className="toi-meta-value fin-tabular">${grossExposure.toLocaleString()}</div></div>
        <div><div className="toi-meta-label">Order Flow</div><div className="toi-meta-value fin-tabular">{ordersCount}</div></div>
        <div><div className="toi-meta-label">Positions</div><div className="toi-meta-value fin-tabular">{positions.length}</div></div>
        <div><div className="toi-meta-label">Open Breaks</div><div className="toi-meta-value fin-tabular">{exceptionsCount}</div></div>
      </div>

      {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in for live tenant metrics</div>}

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: 8, marginTop: 8 }}>
        {activeWidgets.includes('pnl') && (
          <div className="toi-panel" style={{ padding: 8 }}>
            <div className="toi-meta-label">Intraday P&amp;L Progression</div>
            <div className="fin-tabular" style={{ fontSize: 13, marginTop: 4 }}>No data</div>
          </div>
        )}
        {activeWidgets.includes('volume') && (
          <div className="toi-panel" style={{ padding: 8 }}>
            <div className="toi-meta-label">Volume Split (Dark vs Lit)</div>
            <div className="fin-tabular" style={{ fontSize: 13, marginTop: 4 }}>No data</div>
          </div>
        )}
        {activeWidgets.includes('top5') && (
          <div className="toi-panel" style={{ padding: 8 }}>
            <div className="toi-meta-label">Top 5 Positions</div>
            {positions.slice(0, 5).map((p) => (
              <div key={`${p.accountId}-${p.instrumentId}`} className="fin-tabular" style={{ fontSize: 11, display: 'flex', justifyContent: 'space-between' }}>
                <span>{p.instrumentId}</span>
                <span>{p.netQuantity}</span>
              </div>
            ))}
            {positions.length === 0 && <div style={{ fontSize: 11, color: 'var(--text-secondary)' }}>No open positions</div>}
          </div>
        )}
        {activeWidgets.includes('alerts') && (
          <div className="toi-panel" style={{ padding: 8 }}>
            <div className="toi-meta-label">System Alerts Feed</div>
            <div style={{ display: 'flex', gap: 4, marginTop: 4, flexWrap: 'wrap' }}>
              <Pill label={`Recon Breaks: ${exceptionsCount}`} tone={exceptionsCount > 0 ? 'warning' : 'positive'} />
              <Pill label={killSwitchActive ? 'Kill Switch Armed' : 'Execution Clear'} tone={killSwitchActive ? 'negative' : 'positive'} />
            </div>
          </div>
        )}
        {activeWidgets.includes('recon') && (
          <div className="toi-panel" style={{ padding: 8 }}>
            <div className="toi-meta-label">Reconciliation Status</div>
            <div className="fin-tabular" style={{ fontSize: 12, marginTop: 4 }}>Open Breaks: {exceptionsCount}</div>
          </div>
        )}
      </div>
    </div>
  );
}
