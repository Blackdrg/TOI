import { useEffect, useState } from 'react';
import type { ExecutionOrder, FinOpsApiClient } from '../../api/client';
import { ORDER_STATUSES } from '../../api/types';
import { HighDensityGrid, KillSwitchBadge, type GridColumn } from '../../design-system';

export interface ExecutionWorkspaceProps {
  apiClient: FinOpsApiClient | null;
  ticker: string;
  killSwitchActive: boolean;
  onKillSwitchChange: (active: boolean) => void;
}

export function ExecutionWorkspace({ apiClient, ticker, killSwitchActive, onKillSwitchChange }: ExecutionWorkspaceProps) {
  const [orders, setOrders] = useState<Array<ExecutionOrder & { id: string }>>([]);
  const [selected, setSelected] = useState<(ExecutionOrder & { id: string }) | null>(null);
  const [filterText, setFilterText] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [algoStrategy, setAlgoStrategy] = useState<'TWAP' | 'VWAP' | 'POV' | 'SMART'>('SMART');
  const [statusMsg, setStatusMsg] = useState('');
  const [confirmKillSwitch, setConfirmKillSwitch] = useState(false);

  const loadOrders = async () => {
    if (!apiClient) return;
    try {
      const list = await apiClient.getOrders();
      setOrders((Array.isArray(list) ? list : []).map((o) => ({ ...o, id: o.orderId })));
    } catch (err) {
      setStatusMsg(err instanceof Error ? err.message : 'Failed to load orders');
    }
  };

  useEffect(() => {
    void loadOrders();
  }, [apiClient]);

  const enriched = orders.map((o) => {
    const ext = o as unknown as { filledQuantity?: number; avgFillPrice?: number; vwap?: number };
    const filledQty = Number(ext.filledQuantity ?? 0);
    const pct = o.quantity > 0 ? Math.min(100, Math.round((filledQty / o.quantity) * 100)) : 0;
    const computedVwap = ext.vwap ?? ext.avgFillPrice;
    return {
      ...o,
      filledPct: `${pct}%`,
      vwap: computedVwap != null && filledQty > 0 ? computedVwap.toFixed(2) : '—',
    };
  });

  const filtered = enriched.filter((o) =>
    (!statusFilter || o.state === statusFilter) &&
    (!filterText.trim() ||
      o.instrumentId.toLowerCase().includes(filterText.toLowerCase()) ||
      o.orderId.toLowerCase().includes(filterText.toLowerCase()) ||
      o.state.toLowerCase().includes(filterText.toLowerCase()))
  );

  const cols: GridColumn<(typeof enriched)[0]>[] = [
    { key: 'orderId', label: 'Order ID' },
    { key: 'instrumentId', label: 'Symbol' },
    { key: 'side', label: 'Side' },
    { key: 'quantity', label: 'Qty', numeric: true },
    { key: 'filledPct', label: '% Filled', numeric: true },
    { key: 'limitPrice', label: 'Limit', numeric: true },
    { key: 'vwap', label: 'VWAP', numeric: true },
    { key: 'state', label: 'State' },
  ];

  return (
    <div className="toi-workspace" data-workspace-theme="execution" data-testid={`mfe-execution-${ticker}`}>
      <div className="toi-panel">
        <div className="toi-header-bar">
          <span>EXECUTION BLOTTER ({filtered.length})</span>
          <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
            <KillSwitchBadge active={killSwitchActive} />
            <select
              aria-label="Order Status Filter"
              className="fin-input"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
            >
              <option value="">All States</option>
              {ORDER_STATUSES.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </select>
            <select
              aria-label="Algo Strategy"
              className="fin-input"
              value={algoStrategy}
              onChange={(e) => setAlgoStrategy(e.target.value as 'TWAP' | 'VWAP' | 'POV' | 'SMART')}
            >
              <option value="SMART">SMART</option>
              <option value="TWAP">TWAP</option>
              <option value="VWAP">VWAP</option>
              <option value="POV">POV</option>
            </select>
            <input
              className="fin-input"
              placeholder="Filter symbol/order/state..."
              value={filterText}
              onChange={(e) => setFilterText(e.target.value)}
            />
            <button type="button" className="fin-btn" disabled={!apiClient} onClick={() => void loadOrders()}>
              Refresh
            </button>
            {!confirmKillSwitch ? (
              <button
                type="button"
                className="fin-btn fin-btn-sell"
                disabled={!apiClient}
                onClick={() => setConfirmKillSwitch(true)}
              >
                Kill Switch
              </button>
            ) : (
              <div style={{ display: 'flex', gap: 4 }}>
                <button
                  type="button"
                  className="fin-btn fin-btn-sell"
                  disabled={!apiClient}
                  onClick={async () => {
                    if (!apiClient) return;
                    setConfirmKillSwitch(false);
                    const res = await apiClient.activateKillSwitch('Terminal emergency kill switch');
                    onKillSwitchChange(res.killSwitchActive);
                    setStatusMsg(`Kill switch activated · cancelled ${res.cancelledOrders} orders`);
                    await loadOrders();
                  }}
                >
                  Confirm Kill Switch
                </button>
                <button
                  type="button"
                  className="fin-btn"
                  onClick={() => setConfirmKillSwitch(false)}
                >
                  Cancel
                </button>
              </div>
            )}
          </div>
        </div>
        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to view live execution blotter</div>}
        {statusMsg && <div className="fin-mfe-kpis"><span>{statusMsg}</span></div>}
        <HighDensityGrid rows={filtered} columns={cols} rowHeight={26} viewportHeight={220} onRowSelect={setSelected} />
      </div>
      {selected && (
        <div className="toi-panel">
          <div className="toi-header-bar">
            <span>ORDER DETAIL · {selected.orderId}</span>
          </div>
          <div className="toi-meta-strip">
            <div><div className="toi-meta-label">Account</div><div className="toi-meta-value">{selected.accountId}</div></div>
            <div><div className="toi-meta-label">Instrument</div><div className="toi-meta-value">{selected.instrumentId}</div></div>
            <div><div className="toi-meta-label">Side / Qty</div><div className="toi-meta-value">{selected.side} {selected.quantity}</div></div>
            <div><div className="toi-meta-label">State</div><div className="toi-meta-value">{selected.state}</div></div>
          </div>
        </div>
      )}
    </div>
  );
}
