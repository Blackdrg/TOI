import React from 'react';
import { TerminalDensity, TerminalTheme } from './layout';

export const TerminalButton: React.FC<{
  label: string;
  tone?: 'default' | 'primary' | 'danger';
  onClick: () => void;
}> = ({ label, tone = 'default', onClick }) => {
  const border = tone === 'danger' ? 'var(--fin-status-breach)' : tone === 'primary' ? 'var(--fin-accent)' : 'var(--fin-border)';
  return (
    <button
      onClick={onClick}
      className="fin-tabular"
      style={{
        background: 'var(--fin-surface-elevated)',
        color: 'var(--fin-text)',
        border: `1px solid ${border}`,
        padding: '2px 8px',
        fontSize: '11px',
        cursor: 'pointer'
      }}
    >
      {label}
    </button>
  );
};

export const TickerInput: React.FC<{ value: string; onChange: (v: string) => void }> = ({ value, onChange }) => (
  <input
    aria-label="Ticker"
    className="fin-tabular"
    value={value}
    onChange={(e) => onChange(e.target.value.toUpperCase())}
    style={{ width: 90, background: 'var(--fin-bg)', color: 'var(--fin-text)', border: '1px solid var(--fin-border)', padding: '2px 6px' }}
  />
);

export const NumericStepper: React.FC<{ value: number; step?: number; onChange: (v: number) => void }> = ({ value, step = 100, onChange }) => (
  <div style={{ display: 'inline-flex', alignItems: 'center', gap: 2 }}>
    <TerminalButton label="-" onClick={() => onChange(value - step)} />
    <span className="fin-tabular" style={{ minWidth: 50, textAlign: 'right' }}>{value}</span>
    <TerminalButton label="+" onClick={() => onChange(value + step)} />
  </div>
);

export const SideToggle: React.FC<{ value: 'BUY' | 'SELL'; onChange: (v: 'BUY' | 'SELL') => void }> = ({ value, onChange }) => (
  <div style={{ display: 'inline-flex', gap: 2 }}>
    {(['BUY', 'SELL'] as const).map((side) => (
      <button
        key={side}
        onClick={() => onChange(side)}
        className="fin-tabular"
        style={{
          padding: '2px 8px',
          border: `1px solid ${value === side ? (side === 'BUY' ? 'var(--fin-tick-up)' : 'var(--fin-tick-down)') : 'var(--fin-border)'}`,
          background: 'var(--fin-surface)',
          color: value === side ? (side === 'BUY' ? 'var(--fin-tick-up)' : 'var(--fin-tick-down)') : 'var(--fin-text-muted)',
          cursor: 'pointer'
        }}
      >
        {side}
      </button>
    ))}
  </div>
);

export const OrderTypeSelect: React.FC<{ value: string; onChange: (v: string) => void }> = ({ value, onChange }) => (
  <select
    aria-label="Order Type"
    value={value}
    onChange={(e) => onChange(e.target.value)}
    className="fin-tabular"
    style={{ background: 'var(--fin-bg)', color: 'var(--fin-text)', border: '1px solid var(--fin-border)', padding: '2px 4px' }}
  >
    <option value="LIMIT">LIMIT</option>
    <option value="MARKET">MARKET</option>
    <option value="VWAP">VWAP</option>
  </select>
);

export const DensitySwitcher: React.FC<{ value: TerminalDensity; onChange: (v: TerminalDensity) => void }> = ({ value, onChange }) => (
  <select
    aria-label="Density"
    value={value}
    onChange={(e) => onChange(e.target.value as TerminalDensity)}
    className="fin-tabular"
    style={{ background: 'var(--fin-surface-elevated)', color: 'var(--fin-text)', border: '1px solid var(--fin-border)', fontSize: '10px', padding: '2px 4px' }}
  >
    <option value="compact">COMPACT</option>
    <option value="standard">STANDARD</option>
    <option value="comfort">COMFORT</option>
  </select>
);

export const ThemeSwitcher: React.FC<{ value: TerminalTheme; onChange: (v: TerminalTheme) => void }> = ({ value, onChange }) => (
  <select
    aria-label="Theme"
    value={value}
    onChange={(e) => onChange(e.target.value as TerminalTheme)}
    className="fin-tabular"
    style={{ background: 'var(--fin-surface-elevated)', color: 'var(--fin-text)', border: '1px solid var(--fin-border)', fontSize: '10px', padding: '2px 4px' }}
  >
    <option value="obsidian">OBSIDIAN</option>
    <option value="slate">SLATE</option>
    <option value="amber">AMBER</option>
  </select>
);

export const SearchFilterInput: React.FC<{ value: string; onChange: (v: string) => void }> = ({ value, onChange }) => (
  <input
    aria-label="Filter grid"
    placeholder="Filter..."
    value={value}
    onChange={(e) => onChange(e.target.value)}
    style={{ background: 'var(--fin-bg)', color: 'var(--fin-text)', border: '1px solid var(--fin-border)', padding: '2px 6px', fontSize: '11px' }}
  />
);

export const MfaCodeInput: React.FC<{ value: string; onChange: (v: string) => void }> = ({ value, onChange }) => (
  <input
    aria-label="MFA TOTP Code"
    className="fin-tabular"
    maxLength={6}
    placeholder="6-digit TOTP"
    value={value}
    onChange={(e) => onChange(e.target.value.replace(/\D/g, ''))}
    style={{ width: 110, background: 'var(--fin-bg)', color: 'var(--fin-text)', border: '1px solid var(--fin-border)', padding: '2px 6px' }}
  />
);

export const ShockSlider: React.FC<{
  label: string;
  value: number;
  min: number;
  max: number;
  onChange: (v: number) => void;
}> = ({ label, value, min, max, onChange }) => (
  <label style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: '11px' }}>
    <span>{label}</span>
    <input type="range" min={min} max={max} value={value} onChange={(e) => onChange(Number(e.target.value))} />
    <span className="fin-tabular">{value}%</span>
  </label>
);
