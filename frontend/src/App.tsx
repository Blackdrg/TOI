import React, { useState } from 'react';
import {
  AuditVerification,
  buildCsv,
  DataConflict,
  FinOpsApiClient,
  KillSwitchStatus,
  PositionView,
  ReconException,
  RegulatoryReport,
  StressResult
} from './api/client';

type Tab = 'overview' | 'ledger' | 'dataquality' | 'reconciliation' | 'risk' | 'surveillance' | 'execution' | 'approvals';

export function App() {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [loggedIn, setLoggedIn] = useState(false);
  const [activeTab, setActiveTab] = useState<Tab>('overview');
  const [error, setError] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  const [audit, setAudit] = useState<AuditVerification | null>(null);
  const [killSwitch, setKillSwitch] = useState<KillSwitchStatus | null>(null);
  const [exceptions, setExceptions] = useState<ReconException[]>([]);
  const [conflicts, setConflicts] = useState<DataConflict[]>([]);
  const [positions, setPositions] = useState<PositionView[]>([]);
  const [stressResults, setStressResults] = useState<StressResult[]>([]);
  const [regReport, setRegReport] = useState<RegulatoryReport | null>(null);

  // Order entry form state
  const [orderClientId, setOrderClientId] = useState('');
  const [orderAccount, setOrderAccount] = useState('ACC-1');
  const [orderInstrument, setOrderInstrument] = useState('INST-AAPL');
  const [orderQty, setOrderQty] = useState('100');
  const [orderPrice, setOrderPrice] = useState('195.00');

  const client = () => new FinOpsApiClient(username, password);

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

  return (
    <div style={{ fontFamily: 'system-ui, sans-serif', maxWidth: 1180, margin: '1.5rem auto', padding: '0 1rem' }}>
      <h1>Financial Operations Platform</h1>

      {!loggedIn ? (
        <form onSubmit={handleLogin} style={{ display: 'flex', gap: 10, marginBottom: 20 }}>
          <input aria-label="Username" value={username} onChange={(e) => setUsername(e.target.value)} placeholder="Username" />
          <input aria-label="Password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Password" />
          <button type="submit">Sign In</button>
        </form>
      ) : (
        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 16 }}>
          {(['overview', 'ledger', 'dataquality', 'reconciliation', 'risk', 'surveillance', 'execution', 'approvals'] as Tab[]).map((t) => (
            <button key={t} onClick={() => setActiveTab(t)} style={{ fontWeight: activeTab === t ? 'bold' : 'normal' }}>
              {t.toUpperCase()}
            </button>
          ))}
          <button onClick={refreshOverview}>Refresh Queues</button>
          <button onClick={() => { setLoggedIn(false); setPassword(''); }}>Sign Out</button>
        </div>
      )}

      {error && <div role="alert" style={{ color: '#b91c1c', marginBottom: 12 }}>Error: {error}</div>}
      {statusMsg && <div style={{ color: '#166534', marginBottom: 12 }}>{statusMsg}</div>}

      {loggedIn && activeTab === 'overview' && (
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>
          <section style={{ border: '1px solid #d1d5db', borderRadius: 8, padding: 16 }}>
            <h2>Audit Chain</h2>
            <p>{audit ? `${audit.valid ? 'VALID' : 'BROKEN'} (${audit.totalEvents} events)` : 'Click Refresh Queues'}</p>
          </section>
          <section style={{ border: '1px solid #d1d5db', borderRadius: 8, padding: 16 }}>
            <h2>Execution Kill Switch</h2>
            <p>{killSwitch ? `Orders Allowed: ${killSwitch.ordersAllowed ? 'YES' : 'BLOCKED'}` : 'Unknown'}</p>
          </section>
        </div>
      )}

      {loggedIn && activeTab === 'ledger' && (
        <section>
          <h2>Bitemporal Positions</h2>
          <button onClick={handleReplayPositions}>Replay Positions</button>{' '}
          <button onClick={() => downloadCsv('positions.csv', buildCsv(
            ['Account', 'Instrument', 'Currency', 'NetQty', 'NetCash'],
            positions.map((p) => [p.accountId, p.instrumentId, p.currency, p.netQuantity, p.netCashImpact])
          ))}>Export CSV</button>
          <table border={1} cellPadding={6} style={{ width: '100%', marginTop: 10, borderCollapse: 'collapse' }}>
            <thead><tr><th>Account</th><th>Instrument</th><th>Net Qty</th><th>Net Cash</th></tr></thead>
            <tbody>{positions.map((p) => (
              <tr key={`${p.accountId}-${p.instrumentId}`}><td>{p.accountId}</td><td>{p.instrumentId}</td><td>{p.netQuantity}</td><td>{p.netCashImpact} {p.currency}</td></tr>
            ))}</tbody>
          </table>
        </section>
      )}

      {loggedIn && activeTab === 'dataquality' && (
        <section>
          <h2>Data Quality Conflicts ({conflicts.length})</h2>
          <button onClick={async () => setConflicts(await client().getOpenConflicts())}>Load Open Conflicts</button>
          <ul>{conflicts.map((c) => <li key={c.conflictId}>{c.entityType}:{c.entityId} — {c.fieldName} ({c.chosenSource}: {c.chosenValue})</li>)}</ul>
        </section>
      )}

      {loggedIn && activeTab === 'reconciliation' && (
        <section>
          <h2>Reconciliation &amp; Exceptions ({exceptions.length})</h2>
          <button onClick={async () => { await client().runReconciliation(); setExceptions(await client().getOpenExceptions()); }}>Run Recon</button>{' '}
          <button onClick={() => downloadCsv('exceptions.csv', buildCsv(
            ['ExceptionId', 'BreakType', 'Owner', 'FailProb', 'SuggestedFix'],
            exceptions.map((e) => [e.exceptionId, e.breakType, e.owner, e.failProbability, e.suggestedFix])
          ))}>Export CSV</button>
          <ul>{exceptions.map((e) => <li key={e.exceptionId}>{e.breakType} | {e.owner} | {(e.failProbability * 100).toFixed(1)}% | {e.suggestedFix}</li>)}</ul>
        </section>
      )}

      {loggedIn && activeTab === 'risk' && (
        <section>
          <h2>Risk Stress Suite</h2>
          <button onClick={async () => setStressResults(await client().runStress(1000000, 500000))}>Run Standard Stress</button>
          <ul>{stressResults.map((s) => <li key={s.scenarioName}>{s.scenarioName}: Total Loss = {s.totalStressLoss}</li>)}</ul>
        </section>
      )}

      {loggedIn && activeTab === 'surveillance' && (
        <section>
          <h2>Compliance &amp; Regulatory Reporting</h2>
          <button onClick={async () => setRegReport(await client().getRegulatoryReport('SEC_FINRA', new Date(Date.now() - 86400000).toISOString(), new Date().toISOString()))}>
            Generate SEC/FINRA Report
          </button>
          {regReport && <pre>{JSON.stringify(regReport, null, 2)}</pre>}
        </section>
      )}

      {loggedIn && activeTab === 'execution' && (
        <section>
          <h2>Order Entry &amp; Kill Switch</h2>
          <form onSubmit={handleSubmitOrder} style={{ display: 'flex', gap: 8, marginBottom: 12 }}>
            <input aria-label="ClientOrderId" value={orderClientId} onChange={(e) => setOrderClientId(e.target.value)} placeholder="ClientOrderId" />
            <input aria-label="Account" value={orderAccount} onChange={(e) => setOrderAccount(e.target.value)} placeholder="Account" />
            <input aria-label="Instrument" value={orderInstrument} onChange={(e) => setOrderInstrument(e.target.value)} placeholder="Instrument" />
            <input aria-label="Quantity" value={orderQty} onChange={(e) => setOrderQty(e.target.value)} placeholder="Qty" />
            <input aria-label="Price" value={orderPrice} onChange={(e) => setOrderPrice(e.target.value)} placeholder="Price" />
            <button type="submit">Submit Order</button>
          </form>
          <button onClick={async () => { await client().activateKillSwitch('UI emergency stop'); setKillSwitch(await client().getKillSwitchStatus()); }}>
            Activate Kill Switch
          </button>
        </section>
      )}

      {loggedIn && activeTab === 'approvals' && (
        <section>
          <h2>Maker-Checker Approvals</h2>
          <button onClick={async () => { await client().submitApproval('CONFIG_CHANGE', 'CAL-US', 'Update holiday'); setStatusMsg('Approval submitted'); }}>
            Submit Sample Approval
          </button>
        </section>
      )}
    </div>
  );
}
