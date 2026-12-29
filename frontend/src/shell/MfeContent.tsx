import React, { useMemo, useState } from 'react';
import { FinOpsApiClient } from '../api/client';
import type { MfeId } from './mfeRegistry';
import { App as LegacyApp } from '../App';
import { useMarketStream } from '../streaming/useMarketStream';

const QuantAnalyticsDashboard = React.lazy(() =>
  import('../charts/QuantAnalyticsDashboard').then((m) => ({ default: m.QuantAnalyticsDashboard }))
);
const NotebookPane = React.lazy(() =>
  import('../components/NotebookPane').then((m) => ({ default: m.NotebookPane }))
);
import {
  BreachBanner,
  DepthBar,
  HighDensityGrid,
  KillSwitchBadge,
  MfaCodeInput,
  ShockSlider,
  SimulationWaterMark,
  SparklineChart,
  VarWaterfall,
  type GridColumn,
} from '../design-system';
import { runWhatIfSimulation } from '../domain/whatIfEngine';
import { evaluatePreTradeGuardrails } from '../domain/preTradeGuardrails';

interface MfeContentProps {
  mfeId: MfeId;
  ticker: string;
  mfaVerified: boolean;
  onVerifyMfa: (code: string) => void;
  username?: string;
  password?: string;
}

const SAMPLE_POSITIONS = [
  { id: '1', symbol: 'NVDA', qty: '12,500', price: '138.42', pnl: '+42,180', var99: '-18,400' },
  { id: '2', symbol: 'AAPL', qty: '8,200', price: '229.15', pnl: '+11,940', var99: '-9,120' },
  { id: '3', symbol: 'MSFT', qty: '6,400', price: '441.80', pnl: '-4,320', var99: '-12,650' },
  { id: '4', symbol: 'TSLA', qty: '3,100', price: '254.90', pnl: '+19,800', var99: '-21,300' },
  { id: '5', symbol: 'AMZN', qty: '5,000', price: '208.60', pnl: '+7,450', var99: '-10,200' },
];

export const MfeContent: React.FC<MfeContentProps> = ({
  mfeId,
  ticker,
  mfaVerified,
  onVerifyMfa,
  username,
  password,
}) => {
  const [mfaCode, setMfaCode] = useState('');
  const [orderSide, setOrderSide] = useState<'BUY' | 'SELL'>('BUY');
  const [orderQty, setOrderQty] = useState('1000');
  const [eqShock, setEqShock] = useState(0);
  const [liveStatus, setLiveStatus] = useState<string | null>(null);
  const [positions, setPositions] = useState<Array<{ id: string; symbol: string; qty: string; price: string; pnl: string; var99: string }>>([]);
  const [positionsLoading, setPositionsLoading] = useState(false);
  const [positionsError, setPositionsError] = useState<string | null>(null);
  const [killSwitchActive, setKillSwitchActive] = useState<boolean | null>(null);
  const [auditStatus, setAuditStatus] = useState<string | null>(null);
  const [reconExceptions, setReconExceptions] = useState<Array<{ id: string; breakType: string; owner: string; failProb: string; status: string }>>([]);
  const [reconStatus, setReconStatus] = useState<string | null>(null);
  const [survReport, setSurvReport] = useState<{ reportId: string; jurisdiction: string; count: number; cases: string[] } | null>(null);
  const [survError, setSurvError] = useState<string | null>(null);
  const [orderStatus, setOrderStatus] = useState<string | null>(null);
  const [dqConflicts, setDqConflicts] = useState<Array<{ id: string; entity: string; field: string; status: string }>>([]);
  const stream = useMarketStream([ticker]);
  const apiClient = useMemo(() => (username ? new FinOpsApiClient(username, password ?? '') : null), [username, password]);

  React.useEffect(() => {
    if (!apiClient) return;
    if (mfeId === 'PORT') {
      setPositionsLoading(true);
      setPositionsError(null);
      apiClient
        .getPositions()
        .then((rows) => {
          setPositions(
            rows.map((r, idx) => ({
              id: `${r.accountId}-${r.instrumentId}-${idx}`,
              symbol: r.instrumentId,
              qty: r.netQuantity.toLocaleString(),
              price: '—',
              pnl: r.netCashImpact.toLocaleString(),
              var99: '—',
            }))
          );
        })
        .catch((err: unknown) => {
          setPositionsError(err instanceof Error ? err.message : 'Failed to load positions');
        })
        .finally(() => setPositionsLoading(false));
    } else if (mfeId === 'AUDIT') {
      apiClient
        .getKillSwitchStatus()
        .then((ks) => setKillSwitchActive(ks.killSwitchActive))
        .catch(() => setKillSwitchActive(null));
      apiClient
        .verifyAuditChain()
        .then((v) => setAuditStatus(`${v.valid ? 'VALID' : 'BROKEN'} · ${v.totalEvents} events · ${v.message}`))
        .catch((err: unknown) => setAuditStatus(err instanceof Error ? err.message : 'Audit check failed'));
    } else if (mfeId === 'RECONCILIATION') {
      apiClient
        .getOpenExceptions()
        .then((rows) =>
          setReconExceptions(
            rows.map((r) => ({
              id: r.exceptionId,
              breakType: r.breakType,
              owner: r.owner,
              failProb: `${(r.failProbability * 100).toFixed(1)}%`,
              status: r.status,
            }))
          )
        )
        .catch((err: unknown) => setReconStatus(err instanceof Error ? err.message : 'Failed to load exceptions'));
    } else if (mfeId === 'SURVEILLANCE') {
      setSurvError(null);
      apiClient
        .getRegulatoryReport('SEC', new Date(Date.now() - 7 * 86400_000).toISOString(), new Date().toISOString())
        .then((r) =>
          setSurvReport({
            reportId: r.reportId,
            jurisdiction: r.jurisdiction,
            count: r.reportableCaseCount,
            cases: r.caseIds,
          })
        )
        .catch((err: unknown) => setSurvError(err instanceof Error ? err.message : 'Failed to load surveillance report'));
    } else if (mfeId === 'DATAQUALITY') {
      apiClient
        .getOpenConflicts()
        .then((rows) =>
          setDqConflicts(
            rows.map((r) => ({
              id: r.conflictId,
              entity: `${r.entityType}:${r.entityId}`,
              field: r.fieldName,
              status: r.status,
            }))
          )
        )
        .catch(() => setDqConflicts([]));
    }
  }, [apiClient, mfeId]);

  const columns: GridColumn<(typeof SAMPLE_POSITIONS)[0]>[] = useMemo(
    () => [
      { key: 'symbol', label: 'SYMBOL', width: '90px' },
      { key: 'qty', label: 'QTY', width: '90px', align: 'right' },
      { key: 'price', label: 'LAST', width: '90px', align: 'right' },
      { key: 'pnl', label: 'DAY P&L', width: '100px', align: 'right' },
      { key: 'var99', label: 'VaR 99%', width: '100px', align: 'right' },
    ],
    []
  );

  if (mfeId === 'RISK') {
    const sim = runWhatIfSimulation(
      [{ symbol: ticker, marketValue: 1_730_250, beta: 1.42, baseVar99: 18400 }],
      { equityShockPct: eqShock, volShockPct: Math.abs(eqShock) * 2, ratesShockBps: 0 },
      75000
    );
    return (
      <div className="fin-mfe-body" data-testid={`mfe-risk-${ticker}`}>
        <div className="fin-sim-banner" data-testid="sim-banner-risk">
          SIMULATED · {new Date().toISOString()} · CONN: LOCAL_SIMULATION
        </div>
        {eqShock !== 0 && <SimulationWaterMark active />}
        <div className="fin-mfe-kpis">
          <span>
            {ticker} VaR(99%): <strong className="fin-tabular">-${sim.stressedVar99.toLocaleString()}</strong>
          </span>
          <span>
            Stressed P&L: <strong className="fin-tabular">${sim.stressedPnl.toLocaleString()}</strong>
          </span>
          <span>
            Delta: <strong className="fin-tabular">+0.68</strong>
          </span>
        </div>
        <ShockSlider label="Eq Shock %" value={eqShock} min={-20} max={20} onChange={setEqShock} />
        <button
          type="button"
          className="fin-btn"
          onClick={async () => {
            if (!apiClient) return;
            const res = await apiClient.runWhatIf({
              symbol: ticker,
              marketValue: 1_730_250,
              beta: 1.42,
              baseVar99: 18400,
              equityShockPct: eqShock,
              volShockPct: Math.abs(eqShock) * 2,
              maxVar99Limit: 75000,
            });
            setLiveStatus(`LIVE WHAT-IF: VaR99=$${res.stressedVar99} P&L=$${res.stressedPnl} (${res.breached ? 'BREACH' : 'OK'})`);
          }}
        >
          Run Live What-If
        </button>
        {liveStatus && <div className="fin-mfe-kpis"><span>{liveStatus}</span></div>}
        <VarWaterfall
          items={[
            { label: 'Eq', value: -12400 },
            { label: 'Vol', value: -4200 },
            { label: 'Rates', value: 1800 },
            { label: 'Net', value: -14800 },
          ]}
        />
        <SparklineChart values={[132, 134, 133, 136, 138, 137, 138.42]} />
      </div>
    );
  }

  if (mfeId === 'PORT') {
    return (
      <div className="fin-mfe-body" data-testid={`mfe-port-${ticker}`}>
        {!apiClient && (
          <div className="fin-sim-banner" data-testid="sim-banner-port">
            DISCONNECTED · Sign in to load live portfolio positions
          </div>
        )}
        {positionsLoading && <div className="fin-mfe-kpis">Loading positions...</div>}
        {positionsError && <div className="fin-mfe-kpis">Error: {positionsError}</div>}
        {!positionsLoading && !positionsError && apiClient && positions.length === 0 && (
          <div className="fin-mfe-kpis">No positions found for current tenant.</div>
        )}
        <HighDensityGrid
          rows={positions}
          columns={columns}
          rowHeight={26}
          viewportHeight={180}
        />
      </div>
    );
  }

  if (mfeId === 'ORDER') {
    const guardrail = evaluatePreTradeGuardrails({
      symbol: ticker,
      side: orderSide,
      qty: Number(orderQty) || 0,
      limitPrice: 138.42,
      referencePrice: 138.42,
      mfaVerified,
      killSwitchActive: false,
    });
    return (
      <div className="fin-mfe-body" data-testid={`mfe-order-${ticker}`}>
        <div className="fin-sim-banner" data-testid="sim-banner-order">
          SIMULATED · {new Date().toISOString()} · CONN: LOCAL_SIMULATION
        </div>
        <div className="fin-order-ticket">
          <div className="fin-order-row">
            <strong>{ticker}</strong>
            <button
              type="button"
              className={`fin-btn ${orderSide === 'BUY' ? 'fin-btn-buy' : ''}`}
              onClick={() => setOrderSide('BUY')}
            >
              BUY
            </button>
            <button
              type="button"
              className={`fin-btn ${orderSide === 'SELL' ? 'fin-btn-sell' : ''}`}
              onClick={() => setOrderSide('SELL')}
            >
              SELL
            </button>
            <input
              aria-label="Order Quantity"
              className="fin-input fin-tabular"
              value={orderQty}
              onChange={(e) => setOrderQty(e.target.value)}
            />
          </div>
          {!mfaVerified ? (
            <div className="fin-mfa-box">
              <span>Step-Up TOTP MFA required for execution:</span>
              <MfaCodeInput
                value={mfaCode}
                onChange={(val) => {
                  setMfaCode(val);
                  if (val.length === 6) onVerifyMfa(val);
                }}
              />
            </div>
          ) : (
            <div className="fin-mfa-ok">
              {guardrail.allowed
                ? `MFA Verified · Ready to route ${orderSide} ${orderQty} ${ticker} ($${guardrail.notional.toLocaleString()})`
                : guardrail.reasons[0]}
              {guardrail.allowed && (
                <button
                  type="button"
                  className="fin-btn"
                  disabled={!apiClient}
                  onClick={async () => {
                    if (!apiClient) return;
                    try {
                      const res = await apiClient.submitOrder({
                        clientOrderId: `ORD-${Date.now()}`,
                        accountId: 'ACC-1',
                        instrumentId: ticker,
                        side: orderSide,
                        quantity: Number(orderQty) || 0,
                        limitPrice: 138.42,
                        mfaCode,
                      });
                      setOrderStatus(`${res.state} · ${res.orderId}${res.rejectReason ? ` (${res.rejectReason})` : ''}`);
                    } catch (err) {
                      setOrderStatus(err instanceof Error ? err.message : 'Order submission failed');
                    }
                  }}
                >
                  Submit Order
                </button>
              )}
              {orderStatus && <div className="fin-mfe-kpis"><span>{orderStatus}</span></div>}
            </div>
          )}
        </div>
      </div>
    );
  }

  if (mfeId === 'BOOK') {
    const tick = stream.ticks[ticker];
    return (
      <div className="fin-mfe-body" data-testid={`mfe-book-${ticker}`}>
        <div className="fin-sim-banner" data-testid="sim-banner-book">
          {stream.connectionState.toUpperCase()} · {ticker} · {tick ? `LAST ${tick.price}` : 'NO LIVE TICKS'}
        </div>
        {tick ? (
          <>
            <DepthBar bidSize={Math.round(tick.bid ?? tick.price)} askSize={Math.round(tick.ask ?? tick.price)} />
          </>
        ) : (
          <div className="fin-mfe-kpis">
            <span>Awaiting live market data stream for {ticker}.</span>
          </div>
        )}
      </div>
    );
  }

  if (mfeId === 'AUDIT') {
    return (
      <div className="fin-mfe-body" data-testid={`mfe-audit-${ticker}`}>
        <KillSwitchBadge active={Boolean(killSwitchActive)} />
        {auditStatus ? (
          <div className="fin-mfe-kpis">
            <span>Audit Chain: <strong>{auditStatus}</strong></span>
          </div>
        ) : (
          <div className="fin-mfe-kpis">
            <span>{apiClient ? 'Verifying audit chain...' : 'Sign in to verify audit chain and kill-switch status.'}</span>
          </div>
        )}
      </div>
    );
  }

  if (mfeId === 'RECONCILIATION') {
    const reconCols: GridColumn<(typeof reconExceptions)[0]>[] = [
      { key: 'id', label: 'EXCEPTION ID' },
      { key: 'breakType', label: 'BREAK TYPE' },
      { key: 'owner', label: 'OWNER' },
      { key: 'failProb', label: 'FAIL PROB' },
      { key: 'status', label: 'STATUS' },
    ];
    return (
      <div className="fin-mfe-body" data-testid="mfe-reconciliation">
        <div className="fin-order-row">
          <button
            type="button"
            className="fin-btn"
            disabled={!apiClient}
            onClick={async () => {
              if (!apiClient) return;
              try {
                const res = await apiClient.runReconciliation();
                setReconStatus(`Run complete: ${JSON.stringify(res)}`);
                const rows = await apiClient.getOpenExceptions();
                setReconExceptions(
                  rows.map((r) => ({
                    id: r.exceptionId,
                    breakType: r.breakType,
                    owner: r.owner,
                    failProb: `${(r.failProbability * 100).toFixed(1)}%`,
                    status: r.status,
                  }))
                );
              } catch (err) {
                setReconStatus(err instanceof Error ? err.message : 'Reconciliation run failed');
              }
            }}
          >
            Run Reconciliation
          </button>
          {reconStatus && <span className="fin-mfe-kpis">{reconStatus}</span>}
        </div>
        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to manage reconciliation exceptions</div>}
        {apiClient && reconExceptions.length === 0 && (
          <div className="fin-mfe-kpis">No open reconciliation exceptions.</div>
        )}
        <HighDensityGrid rows={reconExceptions} columns={reconCols} rowHeight={26} viewportHeight={180} />
      </div>
    );
  }

  if (mfeId === 'QUANT') {
    return (
      <div className="fin-mfe-body" data-testid={`mfe-quant-${ticker}`}>
        <React.Suspense fallback={<div className="fin-mfe-kpis">Loading Quant Analytics...</div>}>
          <QuantAnalyticsDashboard />
        </React.Suspense>
      </div>
    );
  }

  if (mfeId === 'SURVEILLANCE') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-surveillance">
        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to view surveillance cases</div>}
        {survError && <div className="fin-mfe-kpis">Error: {survError}</div>}
        {survReport && (
          <div className="fin-mfe-kpis">
            <span>Jurisdiction: <strong>{survReport.jurisdiction}</strong></span>
            <span>Reportable Cases: <strong>{survReport.count}</strong></span>
            <span>Report ID: <strong>{survReport.reportId}</strong></span>
          </div>
        )}
        {apiClient && !survReport && !survError && <div className="fin-mfe-kpis">Loading surveillance report...</div>}
      </div>
    );
  }

  if (mfeId === 'OVERVIEW') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-overview">
        <div className="fin-mfe-kpis">
          <span>Operations Overview · {ticker}</span>
          <KillSwitchBadge active={Boolean(killSwitchActive)} />
        </div>
        {auditStatus && <div className="fin-mfe-kpis"><span>{auditStatus}</span></div>}
        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to load operations overview</div>}
      </div>
    );
  }

  if (mfeId === 'LEDGER') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-ledger">
        <div className="fin-mfe-kpis">
          <span>Bitemporal Ledger · Positions &amp; FIFO Cost Basis</span>
        </div>
        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to view ledger positions</div>}
        <HighDensityGrid rows={positions} columns={columns} rowHeight={26} viewportHeight={180} />
      </div>
    );
  }

  if (mfeId === 'DATAQUALITY') {
    const dqCols: GridColumn<(typeof dqConflicts)[0]>[] = [
      { key: 'id', label: 'CONFLICT ID' },
      { key: 'entity', label: 'ENTITY' },
      { key: 'field', label: 'FIELD' },
      { key: 'status', label: 'STATUS' },
    ];
    return (
      <div className="fin-mfe-body" data-testid="mfe-dataquality">
        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to view data quality conflicts</div>}
        {apiClient && dqConflicts.length === 0 && (
          <div className="fin-mfe-kpis">No open data quality conflicts.</div>
        )}
        <HighDensityGrid rows={dqConflicts} columns={dqCols} rowHeight={26} viewportHeight={180} />
      </div>
    );
  }

  if (mfeId === 'EXECUTION') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-execution">
        <div className="fin-mfe-kpis">
          <span>Execution Blotter · {ticker}</span>
          <KillSwitchBadge active={Boolean(killSwitchActive)} />
        </div>
        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to view execution blotter</div>}
        {orderStatus && <div className="fin-mfe-kpis"><span>Last Order: {orderStatus}</span></div>}
      </div>
    );
  }

  if (mfeId === 'RISK_OPS') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-risk_ops">
        <div className="fin-mfe-kpis">
          <span>Risk &amp; Margin Operations · {ticker}</span>
        </div>
        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to run stress tests and VaR</div>}
        {liveStatus && <div className="fin-mfe-kpis"><span>{liveStatus}</span></div>}
      </div>
    );
  }

  if (mfeId === 'APPROVALS') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-approvals">
        <div className="fin-mfe-kpis">
          <span>Maker-Checker Approvals</span>
        </div>
        {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to review pending approvals</div>}
      </div>
    );
  }

  if (mfeId === 'NOTEBOOK') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-notebook">
        {!apiClient ? (
          <div className="fin-sim-banner">DISCONNECTED · Sign in to use Notebook</div>
        ) : (
          <React.Suspense fallback={<div className="fin-mfe-kpis">Loading Notebook...</div>}>
            <NotebookPane client={() => apiClient} activeTicker={ticker} onError={(msg) => setLiveStatus(msg)} />
          </React.Suspense>
        )}
      </div>
    );
  }

  if (mfeId === 'REBAL') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-rebal">
        <h4>Portfolio Rebalance &amp; Optimizer ({ticker})</h4>
        <button
          type="button"
          className="fin-btn"
          onClick={() => setLiveStatus('NOT CONFIGURED: Rebalance optimizer requires an external portfolio service')}
        >
          Run Live Rebalance
        </button>
        {liveStatus && <div className="fin-mfe-kpis"><span>{liveStatus}</span></div>}
      </div>
    );
  }

  if (mfeId === 'RFQ') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-rfq">
        <h4>Request for Quote · {ticker}</h4>
        <button
          type="button"
          className="fin-btn"
          onClick={async () => {
            if (!apiClient) return;
            const res = await apiClient.requestRfq(ticker, 100, 'BUY', 138.42);
            setLiveStatus(`LIVE RFQ ${res.rfqId} · ${res.status} @ ${res.dealerQuote}`);
          }}
        >
          Solicit Live RFQ
        </button>
        {liveStatus && <div className="fin-mfe-kpis"><span>{liveStatus}</span></div>}
      </div>
    );
  }

  if (mfeId === 'CHAT') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-chat">
        <h4>Encrypted IB Chat (AES-256-GCM · Audited)</h4>
        <button
          type="button"
          className="fin-btn"
          onClick={async () => {
            if (!apiClient) return;
            const res = await apiClient.sendChat('DESK-EQ-1', `Ping ${ticker}`);
            setLiveStatus(`SENT ${res.messageId} (${res.ciphertext.slice(0, 12)}...)`);
          }}
        >
          Send Encrypted Ping
        </button>
        {liveStatus && <div className="fin-mfe-kpis"><span>{liveStatus}</span></div>}
      </div>
    );
  }

  if (mfeId === 'NEWS') {
    return (
      <div className="fin-mfe-body" data-testid="mfe-news">
        <h4>Aggregated News Wire &amp; Screener · {ticker}</h4>
        <button
          type="button"
          className="fin-btn"
          onClick={async () => {
            if (!apiClient) return;
            const items = await apiClient.getNews(ticker);
            setLiveStatus(items[0] ? `${items[0].source}: ${items[0].headline}` : 'No news');
          }}
        >
          Fetch Live Wire
        </button>
        {liveStatus && <div className="fin-mfe-kpis"><span>{liveStatus}</span></div>}
      </div>
    );
  }

  // LEGACY sandboxed view
  return (
    <div className="fin-mfe-body" data-testid={`mfe-legacy-${ticker}`}>
      <iframe
        title={`Legacy ${ticker}`}
        sandbox="allow-scripts"
        className="fin-legacy-frame"
        srcDoc={`<html><body style="margin:8px;font-family:monospace;background:#0b0e14;color:#cbd5e1;"><div>SANDBOXED LEGACY VIEW · ${ticker}</div></body></html>`}
      />
    </div>
  );
};
