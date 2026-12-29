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
      const [v, stress] = await Promise.all([
        apiClient.runVar({
          accountId: 'ACC-1',
          method: 'MONTE_CARLO',
          portfolioValue: 1_730_250,
          historicalReturns: [-0.012, 0.008, -0.019, 0.014, -0.006, 0.011, -0.022, 0.009],
          confidenceLevel: 0.99,
          horizonDays: 1,
          currency: 'USD',
        }),
        apiClient.runStress(1_730_250, 1_200_000),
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
        <button type="button" className="fin-btn" disabled={!apiClient} onClick={runLiveRisk}>
          Run Live VaR &amp; Stress
        </button>
      </div>

      {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to run live VaR &amp; stress tests</div>}
      {error && <div className="fin-mfe-kpis"><span>Error: {error}</span></div>}

      <div className="toi-split-2">
        <div className="toi-meta-strip" style={{ gridTemplateColumns: '1fr 1fr' }}>
          <div>
            <div className="toi-meta-label">MONTE CARLO VAR (99%)</div>
            <div className="toi-kpi-large">{varRun ? `$${varRun.varAmount.toLocaleString()}` : '—'}</div>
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
