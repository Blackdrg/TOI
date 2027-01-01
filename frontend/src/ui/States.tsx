import React from 'react';

export const Skeleton: React.FC<{ width?: string | number; height?: string | number }> = ({
  width = '100%',
  height = 18,
}) => (
  <div
    aria-busy="true"
    style={{
      width,
      height,
      background: 'var(--surface-elevated)',
      borderRadius: 'var(--radius-sm, 4px)',
      opacity: 0.6,
    }}
  />
);

export const EmptyState: React.FC<{
  title: string;
  reason: string;
  actionLabel?: string;
  onAction?: () => void;
}> = ({ title, reason, actionLabel, onAction }) => (
  <div
    data-testid="empty-state"
    style={{
      padding: 'var(--space-6, 24px)',
      textAlign: 'center',
      border: '1px dashed var(--border-subtle)',
      borderRadius: 'var(--radius-md, 7px)',
      color: 'var(--text-secondary)',
    }}
  >
    <div style={{ fontWeight: 600, color: 'var(--text-primary)', marginBottom: 6 }}>{title}</div>
    <div style={{ fontSize: 12, marginBottom: actionLabel ? 12 : 0 }}>{reason}</div>
    {actionLabel && onAction && (
      <button type="button" className="fin-btn fin-btn-primary" onClick={onAction}>
        {actionLabel}
      </button>
    )}
  </div>
);

export const ErrorState: React.FC<{
  message: string;
  supportRef?: string;
  onRetry?: () => void;
}> = ({ message, supportRef, onRetry }) => (
  <div
    role="alert"
    data-testid="error-state"
    style={{
      padding: 'var(--space-4, 12px)',
      border: '1px solid var(--status-negative)',
      borderRadius: 'var(--radius-md, 7px)',
      background: 'rgba(220, 114, 119, 0.08)',
      color: 'var(--text-primary)',
    }}
  >
    <div style={{ fontWeight: 600, color: 'var(--status-negative)' }}>Unable to load data</div>
    <div style={{ fontSize: 12, marginTop: 4 }}>{message}</div>
    {supportRef && (
      <div style={{ fontSize: 11, color: 'var(--text-secondary)', marginTop: 4 }}>
        Support reference: {supportRef}
      </div>
    )}
    {onRetry && (
      <button type="button" className="fin-btn" onClick={onRetry} style={{ marginTop: 8 }}>
        Retry
      </button>
    )}
  </div>
);

export const StaleMark: React.FC<{ label?: string }> = ({ label = 'STALE' }) => (
  <span
    data-testid="stale-mark"
    style={{
      fontSize: 10,
      fontWeight: 700,
      padding: '1px 6px',
      borderRadius: 4,
      background: 'rgba(216, 166, 94, 0.18)',
      color: 'var(--status-warning)',
      border: '1px solid var(--status-warning)',
    }}
  >
    {label}
  </span>
);

export const SimulatedMark: React.FC<{ label?: string }> = ({ label = 'SIMULATED' }) => (
  <span
    data-testid="simulated-mark"
    style={{
      fontSize: 10,
      fontWeight: 700,
      padding: '1px 6px',
      borderRadius: 4,
      background: 'rgba(102, 143, 206, 0.18)',
      color: 'var(--accent-primary)',
      border: '1px solid var(--accent-primary)',
    }}
  >
    {label}
  </span>
);

export const PermissionDenied: React.FC<{ roleRequired?: string }> = ({ roleRequired }) => (
  <div
    role="alert"
    data-testid="permission-denied"
    style={{
      padding: 'var(--space-6, 24px)',
      border: '1px solid var(--border-subtle)',
      borderRadius: 'var(--radius-md, 7px)',
      color: 'var(--text-secondary)',
    }}
  >
    <div style={{ fontWeight: 600, color: 'var(--text-primary)' }}>Permission denied</div>
    <div style={{ fontSize: 12, marginTop: 4 }}>
      {roleRequired
        ? `This workspace requires the ${roleRequired} role.`
        : 'Your current role does not have access to this workspace.'}
    </div>
  </div>
);
