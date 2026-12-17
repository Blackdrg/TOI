import React from 'react';

export const SparklineChart: React.FC<{ values: number[]; width?: number; height?: number }> = ({ values, width = 90, height = 22 }) => {
  if (values.length < 2) return null;
  const min = Math.min(...values);
  const max = Math.max(...values);
  const span = max - min || 1;
  const pts = values.map((v, i) => `${(i / (values.length - 1)) * width},${height - ((v - min) / span) * (height - 4) - 2}`).join(' ');
  const up = values[values.length - 1] >= values[0];
  return (
    <svg width={width} height={height} aria-label="Sparkline chart">
      <polyline fill="none" stroke={up ? 'var(--fin-tick-up)' : 'var(--fin-tick-down)'} strokeWidth="1.5" points={pts} />
    </svg>
  );
};

export const CandlestickMini: React.FC<{ open: number; high: number; low: number; close: number }> = ({ open, high, low, close }) => {
  const span = high - low || 1;
  const up = close >= open;
  const color = up ? 'var(--fin-tick-up)' : 'var(--fin-tick-down)';
  const yTop = 24 - ((Math.max(open, close) - low) / span) * 20;
  const yBot = 24 - ((Math.min(open, close) - low) / span) * 20;
  return (
    <svg width={14} height={26} aria-label="Candlestick">
      <line x1={7} y1={2} x2={7} y2={24} stroke={color} strokeWidth="1" />
      <rect x={3} y={yTop} width={8} height={Math.max(2, yBot - yTop)} fill={color} />
    </svg>
  );
};

export const DepthBar: React.FC<{ bidSize: number; askSize: number }> = ({ bidSize, askSize }) => {
  const total = bidSize + askSize || 1;
  const bidPct = (bidSize / total) * 100;
  return (
    <div aria-label="Market depth bar" style={{ display: 'flex', height: 6, width: '100%', background: 'var(--fin-surface-elevated)' }}>
      <div style={{ width: `${bidPct}%`, background: 'var(--fin-tick-up)' }} />
      <div style={{ width: `${100 - bidPct}%`, background: 'var(--fin-tick-down)' }} />
    </div>
  );
};

export const VarWaterfall: React.FC<{ items: Array<{ label: string; value: number }> }> = ({ items }) => {
  const max = Math.max(...items.map((i) => Math.abs(i.value)), 1);
  return (
    <div aria-label="VaR Attribution Waterfall" style={{ display: 'flex', flexDirection: 'column', gap: 3 }}>
      {items.map((i) => (
        <div key={i.label} style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: '10px' }}>
          <span className="fin-tabular" style={{ width: 42 }}>{i.label}</span>
          <div style={{ height: 8, width: `${(Math.abs(i.value) / max) * 100}%`, background: 'var(--fin-accent)' }} />
          <span className="fin-tabular">{i.value}</span>
        </div>
      ))}
    </div>
  );
};

export const ExposureHeatmap: React.FC<{ cells: Array<{ label: string; weight: number }> }> = ({ cells }) => (
  <div aria-label="Exposure heatmap" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(54px, 1fr))', gap: 2 }}>
    {cells.map((c) => (
      <div
        key={c.label}
        className="fin-tabular"
        style={{
          padding: 4,
          fontSize: '10px',
          border: '1px solid var(--fin-border)',
          background: c.weight >= 0.5 ? 'rgba(245, 158, 11, 0.25)' : 'var(--fin-surface-elevated)'
        }}
      >
        {c.label} {(c.weight * 100).toFixed(0)}%
      </div>
    ))}
  </div>
);

export const LatencyHistogram: React.FC<{ buckets: number[] }> = ({ buckets }) => {
  const max = Math.max(...buckets, 1);
  return (
    <svg width={100} height={24} aria-label="Latency histogram">
      {buckets.map((b, i) => {
        const h = (b / max) * 20;
        return <rect key={i} x={i * 14} y={22 - h} width={10} height={h} fill="var(--fin-accent)" />;
      })}
    </svg>
  );
};

export const DrawdownArea: React.FC<{ values: number[]; width?: number; height?: number }> = ({ values, width = 100, height = 24 }) => {
  const min = Math.min(...values, -1);
  const pts = values.map((v, i) => `${(i / Math.max(values.length - 1, 1)) * width},${(v / min) * (height - 4)}`).join(' ');
  return (
    <svg width={width} height={height} aria-label="Drawdown area">
      <polyline fill="none" stroke="var(--fin-tick-down)" strokeWidth="1.5" points={pts} />
    </svg>
  );
};

export const RiskGauge: React.FC<{ value: number; limit: number }> = ({ value, limit }) => {
  const pct = Math.min(100, Math.round((value / (limit || 1)) * 100));
  const color = pct >= 100 ? 'var(--fin-status-breach)' : pct >= 80 ? 'var(--fin-status-warn)' : 'var(--fin-status-ok)';
  return (
    <div aria-label="Risk utilization gauge" style={{ width: '100%' }}>
      <div className="fin-tabular" style={{ fontSize: '10px', marginBottom: 2 }}>{pct}% OF LIMIT</div>
      <div style={{ height: 6, background: 'var(--fin-surface-elevated)', border: '1px solid var(--fin-border)' }}>
        <div style={{ height: '100%', width: `${pct}%`, background: color }} />
      </div>
    </div>
  );
};
