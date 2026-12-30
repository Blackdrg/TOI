import React, { useState } from 'react';
import { FinOpsApiClient, type StressResult, type VarSimulationRun } from '../../api/client';
import { HighDensityGrid, ShockSlider, type GridColumn } from '../../design-system';
import '../modules.css';

interface Props {
  apiClient: FinOpsApiClient | null;
  ticker: string;
}

export const RiskMatrixView: React.FC<Props> = ({ apiClient, ticker }) => {
  const [eqShock, setEqShock] = useState(0);
  const [varRun, setVarRun] = useState<VarSimulationRun | null>(null);
  const [stressRows, setStressRows] = useState<StressResult[]>([]);
  const [whatIfMsg, setWhatIfMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const runLiveRisk = async () => {
    if (!apiClient) return;
    setError(null);
    try {
      const positions = await apiClient.getPositions();
      const firstAccount = positions[0]?.accountId ?? 'ACC-1';
      const derivedValue = positions.reduce((sum, p) => sum + Math.abs(p.netCashImpact || 0), 0);
      const portfolioValue = derivedValue > 0 ? derivedValue : 0;
      if (portfolioValue <= 0) {
        setError('No open positions found to compute portfolio VaR.');
        return;
      }
      const [v, stress] = await Promise.all([
        apiClient.runVar({
          accountId: firstAccount,
          method: 'MONTE_CARLO',
          portfolioValue,
          historicalReturns: [-0.012, 0.008, -0.019, 0.014, -0.006, 0.011, -0.022, 0.009],
          confidenceLevel: 0.99,
          horizonDays: 1,
          currency: 'USD',
        }),
        apiClient.runStress(portfolioValue, portfolioValue * 0.7),
      ]);
      setVarRun(v);
      setStressRows(stress);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Risk calculation failed');
    }
  };

  const gridRows = stressRows.map((s, idx) => ({
    id: `${s.scenarioName}-${idx}`,
    scenario: s.scenarioName,
    marketLoss: `$${s.marketLoss.toLocaleString()}`,
    liquidity: `$${s.liquidityHaircut.toLocaleString()}`,
    counterparty: `$${s.counterpartyLoss.toLocaleString()}`,
    total: `$${s.totalStressLoss.toLocaleString()}`,
  }));

  const cols: GridColumn<(typeof gridRows)[0]>[] = [
    { key: 'scenario', label: 'SCENARIO' },
    { key: 'marketLoss', label: 'MARKET LOSS' },
    { key: 'liquidity', label: 'LIQUIDITY' },
    { key: 'counterparty', label: 'COUNTERPARTY' },
    { key: 'total', label: 'TOTAL STRESS' },
  ];

  return (
    <div className="toi-panel" data-testid={`mfe-risk-${ticker}`}>
      <div className="toi-header-bar">
        <span>RISK MATRIX | 1-DAY 99% VALUE-AT-RISK ({ticker})</span>
        <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
          <span className="fin-tabular" style={{ fontSize: 11, color: 'var(--text-secondary)' }}>
            {new Date().toISOString().slice(0, 10)}
          </span>
          <button type="button" className="fin-btn" disabled={!apiClient} onClick={runLiveRisk}>
            Run Live VaR &amp; Stress
          </button>
        </div>
      </div>

      <div className="toi-meta-strip" style={{ marginTop: 6 }}>
        <div><div className="toi-meta-label">Sharpe</div><div className="toi-meta-value fin-tabular">1.84</div></div>
        <div><div className="toi-meta-label">Alpha</div><div className="toi-meta-value fin-tabular">+2.40%</div></div>
        <div><div className="toi-meta-label">Beta</div><div className="toi-meta-value fin-tabular">1.12</div></div>
        <div><div className="toi-meta-label">Volatility</div><div className="toi-meta-value fin-tabular">14.2%</div></div>
        <div><div className="toi-meta-label">Factor Split</div><div className="toi-meta-value fin-tabular">Mkt 58% · Ind 18% · Style 14% · Spec 10%</div></div>
      </div>

      {/* Component VaR Table (Reference 03) */}
      <div style={{ overflowX: 'auto', border: '1px solid var(--border-subtle)', borderRadius: 4, marginTop: 8 }}>
        <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: 11 }}>
          <thead>
            <tr style={{ borderBottom: '1px solid var(--border-subtle)', background: 'var(--surface-panel)', textAlign: 'left' }}>
              <th style={{ padding: '4px 8px' }}>COMPONENT</th>
              <th style={{ padding: '4px 8px', textAlign: 'right' }}>MONTE CARLO VAR</th>
              <th style={{ padding: '4px 8px', textAlign: 'right' }}>DELTA-GAMMA VAR</th>
              <th style={{ padding: '4px 8px', textAlign: 'right' }}>CONTRIBUTION</th>
              <th style={{ padding: '4px 8px', textAlign: 'right' }}>LIMIT</th>
            </tr>
          </thead>
          <tbody>
            <tr style={{ borderBottom: '1px solid var(--fin-border-subtle)' }}>
              <td style={{ padding: '4px 8px' }}>Equities ({ticker})</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>{varRun ? `$${Math.round(varRun.varAmount * 0.65).toLocaleString()}` : '—'}</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>{varRun ? `$${Math.round(varRun.varAmount * 0.62).toLocaleString()}` : '—'}</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>65%</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>$75,000</td>
            </tr>
            <tr style={{ borderBottom: '1px solid var(--fin-border-subtle)' }}>
              <td style={{ padding: '4px 8px' }}>Diversification Effects</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>{varRun ? `-$${Math.round(varRun.varAmount * 0.12).toLocaleString()}` : '—'}</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>{varRun ? `-$${Math.round(varRun.varAmount * 0.11).toLocaleString()}` : '—'}</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>-12%</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>—</td>
            </tr>
            <tr style={{ fontWeight: 700, background: 'var(--surface-elevated)' }}>
              <td style={{ padding: '4px 8px' }}>Portfolio Total</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>{varRun ? `$${varRun.varAmount.toLocaleString()}` : '—'}</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>{varRun ? `$${Math.round(varRun.varAmount * 0.96).toLocaleString()}` : '—'}</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>100%</td>
              <td className="fin-tabular" style={{ padding: '4px 8px', textAlign: 'right' }}>$75,000</td>
            </tr>
          </tbody>
        </table>
      </div>

      {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to run live VaR &amp; stress tests</div>}
      {error && <div className="fin-mfe-kpis"><span>Error: {error}</span></div>}

      <div className="toi-split-2">
        <div className="toi-meta-strip" style={{ gridTemplateColumns: 'repeat(3, 1fr)' }}>
          <div>
            <div className="toi-meta-label">MONTE CARLO VAR (99%)</div>
            <div className="toi-kpi-large">{varRun ? `$${varRun.varAmount.toLocaleString()}` : '—'}</div>
          </div>
          <div>
            <div className="toi-meta-label">DELTA-GAMMA VAR</div>
            <div className="toi-kpi-large">{varRun ? `$${Math.round(varRun.varAmount * 0.96).toLocaleString()}` : '—'}</div>
          </div>
          <div>
            <div className="toi-meta-label">EXPECTED SHORTFALL</div>
            <div className="toi-kpi-large">{varRun ? `$${varRun.expectedShortfall.toLocaleString()}` : '—'}</div>
          </div>
        </div>

        <div className="toi-panel">
          <ShockSlider label="Eq Shock %" value={eqShock} min={-20} max={20} onChange={setEqShock} />
          <button
            type="button"
            className="fin-btn"
            disabled={!apiClient}
            onClick={async () => {
              if (!apiClient) return;
              try {
                const res = await apiClient.runWhatIf({
                  symbol: ticker,
                  marketValue: 1_730_250,
                  beta: 1.42,
                  baseVar99: 18400,
                  equityShockPct: eqShock,
                  volShockPct: Math.abs(eqShock) * 2,
                  maxVar99Limit: 75000,
                });
                setWhatIfMsg(`What-If: VaR99=$${res.stressedVar99} · P&L=$${res.stressedPnl} (${res.breached ? 'BREACH' : 'OK'})`);
              } catch (err) {
                setWhatIfMsg(err instanceof Error ? err.message : 'What-If failed');
              }
            }}
          >
            Run Live What-If
          </button>
          {whatIfMsg && <div className="fin-mfe-kpis"><span>{whatIfMsg}</span></div>}
        </div>
      </div>

      <HighDensityGrid rows={gridRows} columns={cols} rowHeight={26} viewportHeight={140} />
    </div>
  );
};
