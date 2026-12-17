import React from 'react';
import { TerminalButton } from './inputs';

export const BreachBanner: React.FC<{ metric: string; value: string; limit: string }> = ({ metric, value, limit }) => (
  <div role="alert" className="fin-tabular" style={{ padding: '4px 8px', border: '1px solid var(--fin-status-breach)', color: 'var(--fin-status-breach)', fontSize: '11px' }}>
    BREACH: {metric} {value} &gt; LIMIT {limit}
  </div>
);

export const KillSwitchBadge: React.FC<{ active: boolean }> = ({ active }) => (
  <span className="fin-tabular" style={{ padding: '1px 6px', fontSize: '10px', border: `1px solid ${active ? 'var(--fin-status-breach)' : 'var(--fin-status-ok)'}`, color: active ? 'var(--fin-status-breach)' : 'var(--fin-status-ok)' }}>
    KILL SWITCH: {active ? 'ARMED' : 'CLEAR'}
  </span>
);

export const ApprovalStatusChip: React.FC<{ status: 'PENDING' | 'APPROVED' | 'REJECTED' }> = ({ status }) => {
  const color = status === 'APPROVED' ? 'var(--fin-status-ok)' : status === 'REJECTED' ? 'var(--fin-status-breach)' : 'var(--fin-status-pending)';
  return <span className="fin-tabular" style={{ fontSize: '10px', padding: '1px 5px', border: `1px solid ${color}`, color }}>{status}</span>;
};

export const SimulationWaterMark: React.FC<{ active: boolean }> = ({ active }) =>
  active ? (
    <div className="fin-tabular" style={{ padding: '2px 8px', background: 'rgba(245, 158, 11, 0.18)', border: '1px dashed var(--fin-accent)', color: 'var(--fin-accent)', fontSize: '10px' }}>
      SIMULATION // NON-PRODUCTION WHAT-IF WORKSPACE
    </div>
  ) : null;

export const ToastNotice: React.FC<{ tone: 'ok' | 'warn' | 'breach'; message: string }> = ({ tone, message }) => {
  const color = tone === 'ok' ? 'var(--fin-status-ok)' : tone === 'warn' ? 'var(--fin-status-warn)' : 'var(--fin-status-breach)';
  return <div className="fin-tabular" style={{ padding: '4px 8px', borderLeft: `3px solid ${color}`, background: 'var(--fin-surface-elevated)', fontSize: '11px' }}>{message}</div>;
};

export const ConfirmActionDialog: React.FC<{
  open: boolean;
  title: string;
  onConfirm: () => void;
  onCancel: () => void;
}> = ({ open, title, onConfirm, onCancel }) =>
  open ? (
    <div role="alertdialog" aria-label={title} style={{ position: 'fixed', inset: 0, background: 'rgba(0,0,0,0.8)', display: 'grid', placeItems: 'center', zIndex: 50 }}>
      <div style={{ background: 'var(--fin-surface)', border: '1px solid var(--fin-status-breach)', padding: 12 }}>
        <div style={{ marginBottom: 8 }}>{title}</div>
        <div style={{ display: 'flex', gap: 6 }}>
          <TerminalButton label="CONFIRM" tone="danger" onClick={onConfirm} />
          <TerminalButton label="CANCEL" onClick={onCancel} />
        </div>
      </div>
    </div>
  ) : null;

export const TooltipBox: React.FC<{ tip: string; children: React.ReactNode }> = ({ tip, children }) => (
  <span title={tip} style={{ borderBottom: '1px dotted var(--fin-text-muted)', cursor: 'help' }}>
    {children}
  </span>
);
