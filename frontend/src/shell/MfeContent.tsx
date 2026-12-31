import React, { useMemo, useState } from 'react';
import { FinOpsApiClient } from '../api/client';
import type { MfeId } from './mfeRegistry';
import { App as LegacyApp } from '../App';
import { useMarketStream } from '../streaming/useMarketStream';
import { ReconciliationWorkbench } from '../modules/reconciliation/ReconciliationWorkbench';
import { RiskMatrixView } from '../modules/risk/RiskMatrixView';
import { SurveillanceAlertsView } from '../modules/surveillance/SurveillanceAlertsView';
import { ExecutionWorkspace } from '../modules/execution/ExecutionWorkspace';
import { OrderBookWorkspace } from '../modules/book/OrderBookWorkspace';
import { OrderTicketWorkspace } from '../modules/order/OrderTicketWorkspace';
import { ApprovalsWorkspace } from '../modules/approvals/ApprovalsWorkspace';
import { PortfolioWorkspace } from '../modules/portfolio/PortfolioWorkspace';
import { DataQualityWorkspace } from '../modules/dataquality/DataQualityWorkspace';
import { AuditWorkspace } from '../modules/audit/AuditWorkspace';
import { OverviewWorkspace } from '../modules/overview/OverviewWorkspace';
import { ResearchWorkspace } from '../modules/research/ResearchWorkspace';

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
  onVerifyMfa: (code: string) => void | Promise<void>;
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
  const [approvals, setApprovals] = useState<Array<{ requestId: string; requestType: string; entityId: string; maker: string; status: string }>>([]);
  const [approvalStatus, setApprovalStatus] = useState<string>('');
  const [orderQty, setOrderQty] = useState('1000');
  const [orderLimitPrice, setOrderLimitPrice] = useState('100');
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
  const [orders, setOrders] = useState<Array<{ id: string; symbol: string; side: string; qty: string; price: string; state: string }>>([]);
  const stream = useMarketStream([ticker]);
  const apiClient = useMemo(() => (username ? new FinOpsApiClient(username, password ?? '') : null), [username, password]);

  React.useEffect(() => {
    if (!apiClient) return;
    if ((mfeId as string) === 'PORT') {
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
              price: 'â€”',
              pnl: r.netCashImpact.toLocaleString(),
              var99: 'â€”',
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
        .then((v) => setAuditStatus(`${v.valid ? 'VALID' : 'BROKEN'} Â· ${v.totalEvents} events Â· ${v.message}`))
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
    } else if (mfeId === 'EXECUTION') {
      apiClient
        .getOrders()
        .then((rows) =>
          setOrders(
            rows.map((r) => ({
              id: r.orderId,
              symbol: r.instrumentId,
              side: r.side,
              qty: r.quantity.toLocaleString(),
              price: `$${r.limitPrice.toLocaleString()}`,
              state: r.state,
            }))
          )
        )
        .catch(() => setOrders([]));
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
    return <RiskMatrixView apiClient={apiClient} ticker={ticker} />;
  }
  if ((mfeId as string) === 'EXECUTION') {
    return (
      <ExecutionWorkspace
        apiClient={apiClient}
        ticker={ticker}
        killSwitchActive={Boolean(killSwitchActive)}
        onKillSwitchChange={(active) => setKillSwitchActive(active)}
      />
    );
  }
  if ((mfeId as string) === 'BOOK') {
    return <OrderBookWorkspace ticker={ticker} connectionState={stream.connectionState} tick={stream.ticks[ticker]} />;
  }
  if ((mfeId as string) === 'ORDER') {
    return (
      <OrderTicketWorkspace
        apiClient={apiClient}
        ticker={ticker}
        livePrice={stream.ticks[ticker]?.price ?? 0}
        mfaVerified={mfaVerified}
        onVerifyMfa={onVerifyMfa}
      />
    );
  }
  if ((mfeId as string) === 'APPROVALS') {
    return <ApprovalsWorkspace apiClient={apiClient} />;
  }
  if (mfeId === 'PORT' || mfeId === 'LEDGER') {
    return <PortfolioWorkspace apiClient={apiClient} mode={mfeId} ticker={ticker} />;
  }
  if ((mfeId as string) === 'DATAQUALITY') {
    return <DataQualityWorkspace apiClient={apiClient} />;
  }
  if ((mfeId as string) === 'AUDIT') {
    return <AuditWorkspace apiClient={apiClient} ticker={ticker} killSwitchActive={Boolean(killSwitchActive)} />;
  }
  if ((mfeId as string) === 'OVERVIEW') {
    return <OverviewWorkspace apiClient={apiClient} connectionState={stream.connectionState} killSwitchActive={Boolean(killSwitchActive)} />;
  }
  if ((mfeId as string) === 'SURVEILLANCE') {
    return <SurveillanceAlertsView apiClient={apiClient} />;
  }
  if ((mfeId as string) === 'RECONCILIATION') {
    return <ReconciliationWorkbench apiClient={apiClient} username={username} />;
  }
  if ((mfeId as string) === 'RESEARCH') {
    return <ResearchWorkspace apiClient={apiClient} ticker={ticker} />;
  }
  if ((mfeId as string) === 'QUANT') {
    return (
      <div className="fin-mfe-body" data-testid={`mfe-quant-${ticker}`}>
        <React.Suspense fallback={<div className="fin-mfe-kpis">Loading Quant Analytics...</div>}>
          <QuantAnalyticsDashboard />
        </React.Suspense>
      </div>
    );
  }
  if ((mfeId as string) === 'NOTEBOOK') {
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
  if ((mfeId as string) === 'RISK_OPS') {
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
  if ((mfeId as string) === 'REBAL') {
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
  if ((mfeId as string) === 'RFQ') {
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
  if ((mfeId as string) === 'CHAT') {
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
  if ((mfeId as string) === 'NEWS') {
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
        srcDoc={`<html><body style="margin:8px;font-family:monospace;background:#0b0e14;color:#cbd5e1;"><div>SANDBOXED LEGACY VIEW Â· ${ticker}</div></body></html>`}
      />
    </div>
  );
};
