import React, { useEffect, useRef, useState } from 'react';
import {
  AuditVerification,
  buildCsv,
  DataConflict,
  FinOpsApiClient,
  KillSwitchStatus,
  PositionView,
  ReconException,
  RegulatoryReport,
  StressResult,
  VarSimulationRun
} from './api/client';
import { fdc3Bus, Fdc3ChannelId, Fdc3InstrumentContext } from './fdc3/contextBus';
import { NotebookPane } from './components/NotebookPane';

type ModuleId =
  | 'overview'
  | 'ledger'
  | 'dataquality'
  | 'reconciliation'
  | 'risk'
  | 'surveillance'
  | 'execution'
  | 'approvals'
  | 'notebook';

const ALL_MODULES: ModuleId[] = [
  'overview',
  'ledger',
  'dataquality',
  'reconciliation',
  'risk',
  'surveillance',
  'execution',
  'approvals',
  'notebook'
];

export function App() {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [loggedIn, setLoggedIn] = useState(false);
  const [layout, setLayout] = useState<'2x2' | '1x1'>('2x2');
  const [activeTab, setActiveTab] = useState<ModuleId>('overview');
  const [panes, setPanes] = useState<[ModuleId, ModuleId, ModuleId, ModuleId]>([
    'overview',
    'risk',
    'execution',
    'notebook'
  ]);
  const [focusedPaneIdx, setFocusedPaneIdx] = useState<number>(0);

  const [fdc3Channel, setFdc3Channel] = useState<Fdc3ChannelId>('GLOBAL');
  const [activeInstrument, setActiveInstrument] = useState<Fdc3InstrumentContext>({
    type: 'fdc3.instrument',
    name: 'Apple Inc.',
    id: { ticker: 'AAPL', instrumentId: 'INST-AAPL', ISIN: 'US0378331005' }
  });

  const [cmdInput, setCmdInput] = useState('');
  const cmdRef = useRef<HTMLInputElement>(null);

  const [error, setError] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  const [audit, setAudit] = useState<AuditVerification | null>(null);
  const [killSwitch, setKillSwitch] = useState<KillSwitchStatus | null>(null);
  const [exceptions, setExceptions] = useState<ReconException[]>([]);
  const [conflicts, setConflicts] = useState<DataConflict[]>([]);
  const [positions, setPositions] = useState<PositionView[]>([]);
  const [stressResults, setStressResults] = useState<StressResult[]>([]);
  const [varResult, setVarResult] = useState<VarSimulationRun | null>(null);
  const [regReport, setRegReport] = useState<RegulatoryReport | null>(null);

  const [orderClientId, setOrderClientId] = useState('');
  const [orderAccount, setOrderAccount] = useState('ACC-1');
  const [orderInstrument, setOrderInstrument] = useState('INST-AAPL');
  const [orderQty, setOrderQty] = useState('100');
  const [orderPrice, setOrderPrice] = useState('195.00');

  const client = () => new FinOpsApiClient(username, password);

  useEffect(() => {
    return fdc3Bus.subscribe((ctx, ch) => {
      if (ch === fdc3Channel && ctx.type === 'fdc3.instrument') {
        setActiveInstrument(ctx);
        setOrderInstrument(ctx.id.instrumentId);
      }
    });
  }, [fdc3Channel]);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey && e.key.toLowerCase() === 'k') || (e.key === '/' && document.activeElement?.tagName !== 'INPUT')) {
        e.preventDefault();
        cmdRef.current?.focus();
      } else if (e.altKey && e.key.toLowerCase() === 'l') {
        e.preventDefault();
        setLayout((prev) => (prev === '2x2' ? '1x1' : '2x2'));
      } else if (e.altKey && e.key >= '1' && e.key <= '9') {
        e.preventDefault();
        const mod = ALL_MODULES[Number(e.key) - 1];
        if (mod) selectModule(mod);
      } else if (e.key === 'Escape') {
        setError(null);
        setCmdInput('');
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  });

  const selectModule = (mod: ModuleId) => {
    setActiveTab(mod);
    setPanes((prev) => {
      const next: [ModuleId, ModuleId, ModuleId, ModuleId] = [...prev];
      next[focusedPaneIdx] = mod;
      return next;
    });
  };

  const broadcastInstrument = (tickerRaw: string) => {
    const ticker = tickerRaw.trim().toUpperCase();
    if (!ticker) return;
    const instId = ticker.startsWith('INST-') ? ticker : `INST-${ticker}`;
    const cleanTicker = ticker.replace(/^INST-/, '');
    const ctx: Fdc3InstrumentContext = {
      type: 'fdc3.instrument',
      name: cleanTicker,
      id: { ticker: cleanTicker, instrumentId: instId }
    };
    fdc3Bus.broadcast(fdc3Channel, ctx);
    setActiveInstrument(ctx);
    setOrderInstrument(instId);
    setStatusMsg(`FDC3[${fdc3Channel}] -> ${cleanTicker} (${instId})`);
  };

  const executeCommand = async (e: React.FormEvent) => {
    e.preventDefault();
    const raw = cmdInput.trim();
    if (!raw) return;
    const upper = raw.toUpperCase();
    const parts = upper.split(/\s+/);
    setError(null);

    if (upper === 'HELP') {
      setStatusMsg('CMD: <TICKER> <GO> | CTX <TICKER> | OPEN <MOD> | LAYOUT 2X2|1X1 | REPLAY | STRESS | VERIFY | KILL <REASON>');
    } else if (parts[0] === 'CTX' && parts[1]) {
      broadcastInstrument(parts[1]);
    } else if (parts[1] === '<GO>' || parts[1] === 'GO') {
      broadcastInstrument(parts[0]);
    } else if (parts[0] === 'LAYOUT' && (parts[1] === '2X2' || parts[1] === '1X1')) {
      setLayout(parts[1].toLowerCase() as '2x2' | '1x1');
    } else if (parts[0] === 'OPEN' && parts[1]) {
      const target = parts[1].toLowerCase() as ModuleId;
      if (ALL_MODULES.includes(target)) selectModule(target);
      else setError(`Unknown module: ${parts[1]}`);
    } else if (upper === 'REPLAY') {
      await handleReplayPositions();
    } else if (upper === 'STRESS') {
      setStressResults(await client().runStress(1_000_000, 500_000));
      setStatusMsg('Stress suite executed');
    } else if (upper === 'VERIFY') {
      await refreshOverview();
    } else if (parts[0] === 'KILL') {
      await client().activateKillSwitch(parts.slice(1).join(' ') || 'CLI Kill Switch');
      setKillSwitch(await client().getKillSwitchStatus());
      setStatusMsg('KILL SWITCH ACTIVATED');
    } else {
      broadcastInstrument(parts[0]);
    }
    setCmdInput('');
  };

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!username.trim() || !password.trim()) {
      setError('Username and password are required');
      return;
    }
    try {
      const ks = await client().getKillSwitchStatus();
      setKillSwitch(ks);
      setLoggedIn(true);
      setStatusMsg(`Signed in as ${username}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    }
  };

  const refreshOverview = async () => {
    setError(null);
    try {
      const [a, e, c, k] = await Promise.all([
        client().verifyAuditChain(),
        client().getOpenExceptions(),
        client().getOpenConflicts(),
        client().getKillSwitchStatus()
      ]);
      setAudit(a);
      setExceptions(e);
      setConflicts(c);
      setKillSwitch(k);
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    }
  };

  const downloadCsv = (filename: string, csv: string) => {
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleReplayPositions = async () => {
    setError(null);
    try {
      const now = new Date().toISOString();
      setPositions(await client().replayPositions(now, now));
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    }
  };

  const handleSubmitOrder = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    const qtyNum = Number(orderQty);
    const pxNum = Number(orderPrice);
    if (!orderClientId.trim() || !(qtyNum > 0) || !(pxNum > 0)) {
      setError('Order requires non-empty ClientOrderId, positive quantity, and positive limit price');
      return;
    }
    try {
      const res = await client().submitOrder({
        clientOrderId: orderClientId,
        accountId: orderAccount,
        instrumentId: orderInstrument,
        side: 'BUY',
        quantity: qtyNum,
        limitPrice: pxNum,
        decisionPrice: pxNum,
        referencePrice: pxNum,
        currentPositionQty: 0,
        strategy: 'DIRECT',
        targetVenue: 'NASDAQ'
      });
      setStatusMsg(`Order ${res.orderId} -> ${res.state}${res.rejectReason ? ` (${res.rejectReason})` : ''}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    }
  };

  const renderModuleContent = (mod: ModuleId) => {
    switch (mod) {
      case 'overview':
        return (
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 6 }}>
            <section style={{ border: '1px solid var(--border)', padding: 8 }}>
              <h2 style={{ margin: '0 0 4px', fontSize: 11, color: 'var(--sem-cyan)' }}>Audit Chain</h2>
              <div className={audit?.valid ? 'sem-green tabular' : 'sem-amber tabular'}>
                {audit ? `${audit.valid ? 'VALID' : 'BROKEN'} (${audit.totalEvents} events)` : 'Click Refresh Queues'}
              </div>
            </section>
            <section style={{ border: '1px solid var(--border)', padding: 8 }}>
              <h2 style={{ margin: '0 0 4px', fontSize: 11, color: 'var(--sem-cyan)' }}>Execution Kill Switch</h2>
              <div className={killSwitch?.ordersAllowed ? 'sem-green tabular' : 'sem-red tabular'}>
                {killSwitch ? `Orders Allowed: ${killSwitch.ordersAllowed ? 'YES' : 'BLOCKED'}` : 'Unknown'}
              </div>
            </section>
            <section style={{ border: '1px solid var(--border)', padding: 8 }}>
              <div className="sem-muted" style={{ fontSize: 10 }}>OPEN RECON BREAKS</div>
              <div className="sem-amber tabular" style={{ fontSize: 16, fontWeight: 700 }}>{exceptions.length}</div>
            </section>
            <section style={{ border: '1px solid var(--border)', padding: 8 }}>
              <div className="sem-muted" style={{ fontSize: 10 }}>DATA QUALITY CONFLICTS</div>
              <div className="sem-amber tabular" style={{ fontSize: 16, fontWeight: 700 }}>{conflicts.length}</div>
            </section>
          </div>
        );

      case 'ledger':
        return (
          <section>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6 }}>
              <h2 style={{ margin: 0, fontSize: 12 }}>Bitemporal Positions</h2>
              <div style={{ display: 'flex', gap: 4 }}>
                <button className="btn-primary" onClick={handleReplayPositions}>Replay Positions</button>
                <button onClick={() => downloadCsv('positions.csv', buildCsv(
                  ['Account', 'Instrument', 'Currency', 'NetQty', 'NetCash'],
                  positions.map((p) => [p.accountId, p.instrumentId, p.currency, p.netQuantity, p.netCashImpact])
                ))}>Export CSV</button>
              </div>
            </div>
            <table className="desk-table">
              <thead><tr><th>Account</th><th>Instrument</th><th className="num-right">Net Qty</th><th className="num-right">Net Cash</th></tr></thead>
              <tbody>{positions.map((p) => (
                <tr key={`${p.accountId}-${p.instrumentId}`}>
                  <td>{p.accountId}</td>
                  <td className="sem-cyan">{p.instrumentId}</td>
                  <td className={`num-right ${p.netQuantity >= 0 ? 'sem-green' : 'sem-red'}`}>{p.netQuantity}</td>
                  <td className="num-right">{p.netCashImpact} {p.currency}</td>
                </tr>
              ))}</tbody>
            </table>
          </section>
        );

      case 'dataquality':
        return (
          <section>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6 }}>
              <h2 style={{ margin: 0, fontSize: 12 }}>Data Quality Conflicts ({conflicts.length})</h2>
              <button onClick={async () => { try { setConflicts(await client().getOpenConflicts()); } catch (err) { setError(err instanceof Error ? err.message : String(err)); } }}>Load Open Conflicts</button>
            </div>
            <table className="desk-table">
              <thead><tr><th>Entity</th><th>Field</th><th>Preferred</th><th>Value</th><th>Status</th></tr></thead>
              <tbody>{conflicts.map((c) => (
                <tr key={c.conflictId}>
                  <td>{c.entityType}:{c.entityId}</td>
                  <td>{c.fieldName}</td>
                  <td className="sem-cyan">{c.chosenSource}</td>
                  <td className="num-right">{c.chosenValue}</td>
                  <td className="sem-amber">{c.status}</td>
                </tr>
              ))}</tbody>
            </table>
          </section>
        );

      case 'reconciliation':
        return (
          <section>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6 }}>
              <h2 style={{ margin: 0, fontSize: 12 }}>Reconciliation &amp; Exceptions ({exceptions.length})</h2>
              <div style={{ display: 'flex', gap: 4 }}>
                <button className="btn-primary" onClick={async () => { try { await client().runReconciliation(); setExceptions(await client().getOpenExceptions()); } catch (err) { setError(err instanceof Error ? err.message : String(err)); } }}>Run Recon</button>
                <button onClick={() => downloadCsv('exceptions.csv', buildCsv(
                  ['ExceptionId', 'BreakType', 'Owner', 'FailProb', 'SuggestedFix'],
                  exceptions.map((e) => [e.exceptionId, e.breakType, e.owner, e.failProbability, e.suggestedFix])
                ))}>Export CSV</button>
              </div>
            </div>
            <table className="desk-table">
              <thead><tr><th>Break</th><th>Owner</th><th className="num-right">Fail%</th><th>Suggested Fix</th><th>Status</th></tr></thead>
              <tbody>{exceptions.map((e) => (
                <tr key={e.exceptionId}>
                  <td className="sem-red">{e.breakType}</td>
                  <td>{e.owner}</td>
                  <td className="num-right sem-amber">{(e.failProbability * 100).toFixed(1)}%</td>
                  <td>{e.suggestedFix}</td>
                  <td>{e.status}</td>
                </tr>
              ))}</tbody>
            </table>
          </section>
        );

      case 'risk':
        return (
          <section>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6 }}>
              <h2 style={{ margin: 0, fontSize: 12 }}>Risk Stress Suite</h2>
              <div style={{ display: 'flex', gap: 4 }}>
                <button className="btn-primary" onClick={async () => { try { setStressResults(await client().runStress(1_000_000, 500_000)); } catch (err) { setError(err instanceof Error ? err.message : String(err)); } }}>
                  Run Standard Stress
                </button>
                <button onClick={async () => { try { setVarResult(await client().runVar({ accountId: orderAccount, method: 'PARAMETRIC', portfolioValue: 1_000_000, historicalReturns: [0.02, -0.03, 0.015, -0.025, 0.01], confidenceLevel: 0.99, horizonDays: 1, currency: 'USD' })); } catch (err) { setError(err instanceof Error ? err.message : String(err)); } }}>
                  Run VaR (99%)
                </button>
              </div>
            </div>
            {varResult && (
              <div
                role={varResult.limitBreached ? 'alert' : undefined}
                className={varResult.limitBreached ? 'sem-red' : 'sem-green'}
                style={{ border: '1px solid var(--border)', padding: 6, marginBottom: 6 }}
              >
                VaR99: {varResult.varAmount} {varResult.currency} (ES: {varResult.expectedShortfall})
                {varResult.limitBreached && (
                  <strong> — VAR BREACH (RISK-INCREASING ORDERS BLOCKED): {varResult.breachMessage}</strong>
                )}
              </div>
            )}
            <table className="desk-table">
              <thead><tr><th>Scenario</th><th className="num-right">Market</th><th className="num-right">Liquidity</th><th className="num-right">Counterparty</th><th className="num-right">Total Loss</th></tr></thead>
              <tbody>{stressResults.map((s) => (
                <tr key={s.scenarioName}>
                  <td>{s.scenarioName}</td>
                  <td className="num-right">{s.marketLoss.toLocaleString()}</td>
                  <td className="num-right">{s.liquidityHaircut.toLocaleString()}</td>
                  <td className="num-right">{s.counterpartyLoss.toLocaleString()}</td>
                  <td className="num-right sem-red">{s.totalStressLoss.toLocaleString()}</td>
                </tr>
              ))}</tbody>
            </table>
          </section>
        );

      case 'surveillance':
        return (
          <section>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6 }}>
              <h2 style={{ margin: 0, fontSize: 12 }}>Compliance &amp; Regulatory Reporting</h2>
              <button className="btn-primary" onClick={async () => { try { setRegReport(await client().getRegulatoryReport('SEC_FINRA', new Date(Date.now() - 86400000).toISOString(), new Date().toISOString())); } catch (err) { setError(err instanceof Error ? err.message : String(err)); } }}>
                Generate SEC/FINRA Report
              </button>
            </div>
            {regReport && <pre style={{ margin: 0, fontSize: 11 }}>{JSON.stringify(regReport, null, 2)}</pre>}
          </section>
        );

      case 'execution':
        return (
          <section>
            <h2 style={{ margin: '0 0 6px', fontSize: 12 }}>Order Entry &amp; Kill Switch</h2>
            <form onSubmit={handleSubmitOrder} style={{ display: 'flex', gap: 4, flexWrap: 'wrap', marginBottom: 8 }}>
              <input aria-label="ClientOrderId" style={{ width: 110 }} value={orderClientId} onChange={(e) => setOrderClientId(e.target.value)} placeholder="ClientOrderId" />
              <input aria-label="Account" style={{ width: 76 }} value={orderAccount} onChange={(e) => setOrderAccount(e.target.value)} placeholder="Account" />
              <input aria-label="Instrument" style={{ width: 92 }} value={orderInstrument} onChange={(e) => setOrderInstrument(e.target.value)} placeholder="Instrument" />
              <input aria-label="Quantity" style={{ width: 64 }} value={orderQty} onChange={(e) => setOrderQty(e.target.value)} placeholder="Qty" />
              <input aria-label="Price" style={{ width: 72 }} value={orderPrice} onChange={(e) => setOrderPrice(e.target.value)} placeholder="Price" />
              <button className="btn-primary" type="submit">Submit Order</button>
            </form>
            <button className="btn-danger" onClick={async () => { try { await client().activateKillSwitch('UI emergency stop'); setKillSwitch(await client().getKillSwitchStatus()); } catch (err) { setError(err instanceof Error ? err.message : String(err)); } }}>
              Activate Kill Switch
            </button>
          </section>
        );

      case 'approvals':
        return (
          <section>
            <h2 style={{ margin: '0 0 6px', fontSize: 12 }}>Maker-Checker Approvals</h2>
            <button className="btn-primary" onClick={async () => { try { await client().submitApproval('CONFIG_CHANGE', 'CAL-US', 'Update holiday'); setStatusMsg('Approval submitted'); } catch (err) { setError(err instanceof Error ? err.message : String(err)); } }}>
              Submit Sample Approval
            </button>
          </section>
        );

      case 'notebook':
        return <NotebookPane client={client} activeTicker={activeInstrument.id.ticker} onError={setError} />;
    }
  };

  if (!loggedIn) {
    return (
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', height: '100vh', background: 'var(--bg-canvas)' }}>
        <div style={{ border: '1px solid var(--border)', background: 'var(--bg-panel)', padding: 20, width: 380 }}>
          <div className="sem-cyan" style={{ fontSize: 10, marginBottom: 4 }}>FINOPS // FDC3 INSTITUTIONAL TERMINAL</div>
          <h1 style={{ margin: '0 0 12px', fontSize: 16 }}>Financial Operations Platform</h1>
          <form onSubmit={handleLogin} style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            <input aria-label="Username" value={username} onChange={(e) => setUsername(e.target.value)} placeholder="Username" />
            <input aria-label="Password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Password" />
            <button className="btn-primary" type="submit">Sign In</button>
          </form>
          {error && <div role="alert" className="sem-red" style={{ marginTop: 10 }}>Error: {error}</div>}
        </div>
      </div>
    );
  }

  const visiblePaneIndices = layout === '2x2' ? [0, 1, 2, 3] : [focusedPaneIdx];

  return (
    <div className="desk-shell">
      {/* Top Desk Bar */}
      <header className="desk-topbar">
        <strong className="sem-cyan">FINOPS TERMINAL</strong>
        <h1 style={{ margin: 0, fontSize: 12, fontWeight: 600 }}>Financial Operations Platform</h1>
        <div style={{ display: 'flex', gap: 3, flexWrap: 'wrap', flex: 1 }}>
          {ALL_MODULES.map((t, idx) => (
            <button
              key={t}
              className={activeTab === t ? 'btn-active' : ''}
              title={`Alt+${idx + 1}`}
              onClick={() => selectModule(t)}
            >
              {t.toUpperCase()}
            </button>
          ))}
        </div>
        <button onClick={() => setLayout((l) => (l === '2x2' ? '1x1' : '2x2'))} title="Alt+L">
          {layout === '2x2' ? 'LAYOUT: 2x2' : 'LAYOUT: 1x1'}
        </button>
        <button className="btn-primary" onClick={refreshOverview}>Refresh Queues</button>
        <button onClick={() => { setLoggedIn(false); setPassword(''); }}>Sign Out</button>
      </header>

      {/* Command Bar + FDC3 Context Strip */}
      <form className="desk-cmdbar" onSubmit={executeCommand}>
        <span className="sem-cyan">CMD&gt;</span>
        <input
          ref={cmdRef}
          aria-label="Command Bar"
          style={{ flex: 1 }}
          value={cmdInput}
          onChange={(e) => setCmdInput(e.target.value)}
          placeholder="AAPL <GO> | CTX MSFT | OPEN NOTEBOOK | STRESS | REPLAY | VERIFY | HELP (Ctrl+K)"
        />
        <button type="submit">GO</button>
        <span className="sem-muted">FDC3:</span>
        <select aria-label="FDC3 Channel" value={fdc3Channel} onChange={(e) => setFdc3Channel(e.target.value as Fdc3ChannelId)}>
          <option value="GLOBAL">GLOBAL</option>
          <option value="RED">RED</option>
          <option value="GREEN">GREEN</option>
          <option value="BLUE">BLUE</option>
        </select>
        <span className="sem-cyan tabular">{activeInstrument.id.ticker} ({activeInstrument.id.instrumentId})</span>
        <span className={killSwitch?.ordersAllowed ? 'sem-green' : 'sem-red'}>
          {killSwitch?.ordersAllowed ? '● LIVE' : '● HALTED'}
        </span>
      </form>

      {(error || statusMsg) && (
        <div style={{ padding: '2px 8px', background: '#0b1017', borderBottom: '1px solid var(--border)', display: 'flex', gap: 12 }}>
          {error && <span role="alert" className="sem-red">Error: {error}</span>}
          {statusMsg && <span className="sem-green">{statusMsg}</span>}
        </div>
      )}

      {/* Multi-Window Tiled Workspace */}
      <main className={layout === '2x2' ? 'desk-grid-2x2' : 'desk-grid-1x1'}>
        {visiblePaneIndices.map((paneIdx) => {
          const mod = panes[paneIdx];
          const isFocused = focusedPaneIdx === paneIdx;
          return (
            <div
              key={paneIdx}
              className="desk-pane"
              style={{ border: isFocused ? '1px solid var(--sem-cyan)' : undefined }}
              onClick={() => setFocusedPaneIdx(paneIdx)}
            >
              <div className="desk-pane-header">
                <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
                  <span className={isFocused ? 'sem-cyan' : 'sem-muted'}>P{paneIdx + 1}</span>
                  <select
                    aria-label={`Pane ${paneIdx + 1} Module`}
                    value={mod}
                    onChange={(e) => {
                      const nextMod = e.target.value as ModuleId;
                      setPanes((prev) => {
                        const copy: [ModuleId, ModuleId, ModuleId, ModuleId] = [...prev];
                        copy[paneIdx] = nextMod;
                        return copy;
                      });
                    }}
                  >
                    {ALL_MODULES.map((m) => (
                      <option key={m} value={m}>{m.toUpperCase()}</option>
                    ))}
                  </select>
                  <span className="sem-muted">[{fdc3Channel}:{activeInstrument.id.ticker}]</span>
                </div>
                <button
                  onClick={(e) => {
                    e.stopPropagation();
                    setFocusedPaneIdx(paneIdx);
                    setLayout((l) => (l === '2x2' ? '1x1' : '2x2'));
                  }}
                >
                  {layout === '2x2' ? 'MAX' : 'TILE'}
                </button>
              </div>
              <div className="desk-pane-body">
                {renderModuleContent(mod)}
              </div>
            </div>
          );
        })}
      </main>
    </div>
  );
}
