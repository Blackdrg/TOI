import React from 'react';

export interface FilterBarProps {
  children: React.ReactNode;
  onReset?: () => void;
}

export const FilterControlsBar: React.FC<FilterBarProps> = ({ children, onReset }) => (
  <div
    data-testid="ds-filter-bar"
    style={{
      display: 'flex',
      flexWrap: 'wrap',
      gap: 8,
      alignItems: 'center',
      padding: '8px 10px',
      background: 'var(--surface-panel)',
      border: '1px solid var(--border-subtle)',
      borderRadius: 4,
    }}
  >
    {children}
    {onReset && (
      <button type="button" className="fin-btn" onClick={onReset}>
        Reset
      </button>
    )}
  </div>
);

export interface KpiTileProps {
  label: string;
  value: string | number;
  delta?: string;
}

export const KpiTile: React.FC<KpiTileProps> = ({ label, value, delta }) => (
  <div
    data-testid="ds-kpi-tile"
    style={{
      padding: '8px 12px',
      background: 'var(--surface-panel)',
      border: '1px solid var(--border-subtle)',
      borderRadius: 4,
      minWidth: 120,
    }}
  >
    <div style={{ fontSize: 10, textTransform: 'uppercase', color: 'var(--text-secondary)' }}>{label}</div>
    <div className="fin-tabular" style={{ fontSize: 18, fontWeight: 700, marginTop: 2 }}>{value}</div>
    {delta && <div className="fin-tabular" style={{ fontSize: 11, color: 'var(--text-muted)' }}>{delta}</div>}
  </div>
);

export interface WorkflowStepperProps {
  steps: string[];
  activeIndex: number;
}

export const StageStepper: React.FC<WorkflowStepperProps> = ({ steps, activeIndex }) => (
  <div data-testid="ds-stepper" style={{ display: 'flex', gap: 12, alignItems: 'center', flexWrap: 'wrap' }}>
    {steps.map((step, idx) => {
      const done = idx < activeIndex;
      const active = idx === activeIndex;
      return (
        <div key={step} style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 12 }}>
          <span
            style={{
              width: 20,
              height: 20,
              borderRadius: '50%',
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              fontSize: 11,
              fontWeight: 700,
              background: done || active ? 'var(--accent-primary)' : 'var(--surface-elevated)',
              color: done || active ? '#fff' : 'var(--text-secondary)',
            }}
          >
            {done ? '✓' : idx + 1}
          </span>
          <span style={{ fontWeight: active ? 700 : 400 }}>{step}</span>
        </div>
      );
    })}
  </div>
);

export interface DetailDrawerProps {
  open: boolean;
  title: string;
  onClose: () => void;
  children: React.ReactNode;
}

export const DetailDrawer: React.FC<DetailDrawerProps> = ({ open, title, onClose, children }) => {
  if (!open) return null;
  return (
    <aside
      data-testid="ds-detail-drawer"
      style={{
        position: 'fixed',
        top: 0,
        right: 0,
        bottom: 0,
        width: 380,
        maxWidth: '90vw',
        background: 'var(--surface-panel)',
        borderLeft: '1px solid var(--border-subtle)',
        padding: 16,
        zIndex: 50,
        overflowY: 'auto',
        boxShadow: '-4px 0 16px rgba(0,0,0,0.35)',
      }}
    >
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
        <strong>{title}</strong>
        <button type="button" className="fin-btn" onClick={onClose}>
          Close
        </button>
      </div>
      {children}
    </aside>
  );
};

export interface DockablePanelProps {
  title: string;
  children: React.ReactNode;
  actions?: React.ReactNode;
}

export const DockablePanel: React.FC<DockablePanelProps> = ({ title, children, actions }) => (
  <section
    data-testid="ds-dockable-panel"
    style={{
      border: '1px solid var(--border-subtle)',
      borderRadius: 4,
      background: 'var(--surface-panel)',
      display: 'flex',
      flexDirection: 'column',
    }}
  >
    <header
      style={{
        display: 'flex',
        justifyContent: 'space-between',
        alignItems: 'center',
        padding: '6px 10px',
        borderBottom: '1px solid var(--border-subtle)',
        fontSize: 11,
        fontWeight: 700,
        textTransform: 'uppercase',
      }}
    >
      <span>{title}</span>
      {actions}
    </header>
    <div style={{ padding: 10 }}>{children}</div>
  </section>
);
