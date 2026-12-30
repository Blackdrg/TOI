import React from 'react';

export interface PillProps {
  label: string;
  tone?: 'neutral' | 'positive' | 'negative' | 'warning' | 'accent';
  onRemove?: () => void;
}

export const Pill: React.FC<PillProps> = ({ label, tone = 'neutral', onRemove }) => (
  <span className={`toi-pill toi-pill-${tone}`} data-testid="toi-pill">
    <span>{label}</span>
    {onRemove && (
      <button type="button" className="toi-pill-remove" onClick={onRemove} aria-label={`Remove ${label}`}>
        ×
      </button>
    )}
  </span>
);

export interface FilterChip {
  key: string;
  label: string;
  value: string;
}

export const FilterBar: React.FC<{
  filters: FilterChip[];
  onRemove: (key: string) => void;
  onReset?: () => void;
}> = ({ filters, onRemove, onReset }) => {
  if (filters.length === 0) return null;
  return (
    <div className="toi-filter-bar" data-testid="toi-filter-bar">
      {filters.map((f) => (
        <Pill key={f.key} label={`${f.label}: ${f.value}`} tone="accent" onRemove={() => onRemove(f.key)} />
      ))}
      {onReset && (
        <button type="button" className="fin-btn" onClick={onReset}>
          Reset
        </button>
      )}
    </div>
  );
};

export interface StepItem {
  id: string;
  label: string;
  status: 'pending' | 'active' | 'done';
}

export const WorkflowStepper: React.FC<{ steps: StepItem[] }> = ({ steps }) => (
  <div className="toi-stepper" data-testid="toi-stepper">
    {steps.map((s, idx) => (
      <div key={s.id} className={`toi-step toi-step-${s.status}`}>
        <span className="toi-step-dot">{s.status === 'done' ? '✓' : idx + 1}</span>
        <span>{s.label}</span>
      </div>
    ))}
  </div>
);

export interface MenuAction {
  id: string;
  label: string;
  onSelect: () => void;
  danger?: boolean;
}

export const ActionMenu: React.FC<{
  label: string;
  items: MenuAction[];
}> = ({ label, items }) => {
  const [open, setOpen] = React.useState(false);
  return (
    <div className="toi-menu-wrap" style={{ position: 'relative', display: 'inline-block' }}>
      <button type="button" className="fin-btn" onClick={() => setOpen((o) => !o)} aria-expanded={open}>
        {label} ▾
      </button>
      {open && (
        <div className="toi-menu-popover" role="menu">
          {items.map((item) => (
            <button
              key={item.id}
              type="button"
              role="menuitem"
              className={`toi-menu-item${item.danger ? ' toi-menu-danger' : ''}`}
              onClick={() => {
                setOpen(false);
                item.onSelect();
              }}
            >
              {item.label}
            </button>
          ))}
        </div>
      )}
    </div>
  );
};
