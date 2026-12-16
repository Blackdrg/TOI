import React, { useState } from 'react';
import { FinOpsApiClient, StressResult } from '../api/client';

interface NotebookPaneProps {
  client: () => FinOpsApiClient;
  activeTicker: string;
  onError: (msg: string) => void;
}

export function NotebookPane({ client, activeTicker, onError }: NotebookPaneProps) {
  // Cell 1: Black-Scholes
  const [spot, setSpot] = useState('195.00');
  const [strike, setStrike] = useState('200.00');
  const [vol, setVol] = useState('0.24');
  const [bsOut, setBsOut] = useState<{ price: number; delta: number; gamma: number; vega: number; theta: number; rho: number; ms: number } | null>(null);

  // Cell 2: Almgren-Chriss
  const [acQty, setAcQty] = useState('10000');
  const [acKappa, setAcKappa] = useState('2.0');
  const [acOut, setAcOut] = useState<{ slices: number[]; ms: number } | null>(null);

  // Cell 3: Stress Matrix
  const [stressOut, setStressOut] = useState<{ rows: StressResult[]; ms: number } | null>(null);

  const runCell1 = async () => {
    const t0 = performance.now();
    try {
      const res = await client().priceOption({
        optionType: 'CALL',
        spot: Number(spot),
        strike: Number(strike),
        timeYears: 0.5,
        riskFreeRate: 0.045,
        volatility: Number(vol)
      });
      setBsOut({ ...res, ms: Math.round(performance.now() - t0) });
    } catch (err) {
      onError(err instanceof Error ? err.message : String(err));
    }
  };

  const runCell2 = async () => {
    const t0 = performance.now();
    try {
      const slices = await client().almgrenChriss({
        totalQty: Number(acQty),
        horizonT: 1.0,
        kappa: Number(acKappa),
        numSlices: 6
      });
      setAcOut({ slices, ms: Math.round(performance.now() - t0) });
    } catch (err) {
      onError(err instanceof Error ? err.message : String(err));
    }
  };

  const runCell3 = async () => {
    const t0 = performance.now();
    try {
      const rows = await client().runStress(1_000_000, 500_000);
      setStressOut({ rows, ms: Math.round(performance.now() - t0) });
    } catch (err) {
      onError(err instanceof Error ? err.message : String(err));
    }
  };

  const runAll = async () => {
    await Promise.all([runCell1(), runCell2(), runCell3()]);
  };

  const maxSlice = acOut ? Math.max(...acOut.slices, 1) : 1;

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
        <span className="sem-cyan">
          NOTEBOOK // FDC3 CTX: <strong>{activeTicker}</strong>
        </span>
        <button className="btn-primary" onClick={runAll}>Run All Cells</button>
      </div>

      {/* Cell 1: Black-Scholes */}
      <div className="nb-cell">
        <div className="nb-cell-head">
          <span>In [1]: Black–Scholes Call &amp; Greeks ({activeTicker})</span>
          <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
            {bsOut && <span className="sem-green">{bsOut.ms}ms</span>}
            <button onClick={runCell1}>Run</button>
          </div>
        </div>
        <div className="nb-cell-body">
          <div style={{ display: 'flex', gap: 6, marginBottom: 4 }}>
            <label>S <input style={{ width: 64 }} value={spot} onChange={(e) => setSpot(e.target.value)} /></label>
            <label>K <input style={{ width: 64 }} value={strike} onChange={(e) => setStrike(e.target.value)} /></label>
            <label>σ <input style={{ width: 52 }} value={vol} onChange={(e) => setVol(e.target.value)} /></label>
          </div>
          {bsOut && (
            <table className="desk-table">
              <thead><tr><th>Price</th><th>Delta</th><th>Gamma</th><th>Vega</th><th>Theta</th><th>Rho</th></tr></thead>
              <tbody>
                <tr>
                  <td className="num-right sem-cyan">{bsOut.price.toFixed(4)}</td>
                  <td className="num-right">{bsOut.delta.toFixed(4)}</td>
                  <td className="num-right">{bsOut.gamma.toFixed(4)}</td>
                  <td className="num-right">{bsOut.vega.toFixed(4)}</td>
                  <td className="num-right sem-red">{bsOut.theta.toFixed(4)}</td>
                  <td className="num-right">{bsOut.rho.toFixed(4)}</td>
                </tr>
              </tbody>
            </table>
          )}
        </div>
      </div>

      {/* Cell 2: Almgren-Chriss */}
      <div className="nb-cell">
        <div className="nb-cell-head">
          <span>In [2]: Almgren–Chriss Trajectory ({activeTicker})</span>
          <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
            {acOut && <span className="sem-green">{acOut.ms}ms</span>}
            <button onClick={runCell2}>Run</button>
          </div>
        </div>
        <div className="nb-cell-body">
          <div style={{ display: 'flex', gap: 6, marginBottom: 4 }}>
            <label>X <input style={{ width: 68 }} value={acQty} onChange={(e) => setAcQty(e.target.value)} /></label>
            <label>κ <input style={{ width: 48 }} value={acKappa} onChange={(e) => setAcKappa(e.target.value)} /></label>
          </div>
          {acOut && (
            <div style={{ display: 'flex', gap: 4, alignItems: 'flex-end', height: 36, marginTop: 4 }}>
              {acOut.slices.map((s, idx) => (
                <div key={idx} style={{ flex: 1, textAlign: 'center' }}>
                  <div
                    title={`Slice ${idx + 1}: ${s.toFixed(1)}`}
                    style={{
                      height: `${Math.max(4, Math.round((s / maxSlice) * 24))}px`,
                      background: '#38bdf8',
                      marginBottom: 2
                    }}
                  />
                  <span style={{ fontSize: 9 }}>{s.toFixed(0)}</span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Cell 3: Stress & FinOps Tail Risk */}
      <div className="nb-cell">
        <div className="nb-cell-head">
          <span>In [3]: Stress &amp; Tail-Risk Matrix</span>
          <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
            {stressOut && <span className="sem-green">{stressOut.ms}ms</span>}
            <button onClick={runCell3}>Run</button>
          </div>
        </div>
        <div className="nb-cell-body">
          {stressOut && (
            <table className="desk-table">
              <thead><tr><th>Scenario</th><th className="num-right">Market</th><th className="num-right">Liquidity</th><th className="num-right">Counterparty</th><th className="num-right">Total</th></tr></thead>
              <tbody>
                {stressOut.rows.map((r) => (
                  <tr key={r.scenarioName}>
                    <td>{r.scenarioName}</td>
                    <td className="num-right">{r.marketLoss.toLocaleString()}</td>
                    <td className="num-right">{r.liquidityHaircut.toLocaleString()}</td>
                    <td className="num-right">{r.counterpartyLoss.toLocaleString()}</td>
                    <td className="num-right sem-red">{r.totalStressLoss.toLocaleString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      </div>
    </div>
  );
}
