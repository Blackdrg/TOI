import React from 'react';

export const CommandInput: React.FC<{
  value: string;
  placeholder?: string;
  onChange: (v: string) => void;
  onSubmit: (v: string) => void;
}> = ({ value, placeholder = 'AAPL RISK <GO> | CTX MSFT | LPAD | APPS', onChange, onSubmit }) => (
  <input
    aria-label="Terminal Command Line"
    className="fin-tabular"
    value={value}
    placeholder={placeholder}
    onChange={(e) => onChange(e.target.value)}
    onKeyDown={(e) => {
      if (e.key === 'Enter') onSubmit(value);
    }}
    style={{
      flex: 1,
      background: 'var(--fin-bg)',
      color: 'var(--fin-text)',
      border: '1px solid var(--fin-border)',
      padding: '2px 6px',
      fontSize: '11px',
      outline: 'none'
    }}
  />
);

export const CarouselTabBar: React.FC<{
  tabs: Array<{ id: string; label: string }>;
  activeId: string;
  onSelect: (id: string) => void;
  onClose?: (id: string) => void;
}> = ({ tabs, activeId, onSelect, onClose }) => (
  <div role="tablist" style={{ display: 'flex', overflowX: 'auto', gap: '2px', borderBottom: '1px solid var(--fin-border)' }}>
    {tabs.map((t) => {
      const active = t.id === activeId;
      return (
        <div
          key={t.id}
          role="tab"
          aria-selected={active}
          onClick={() => onSelect(t.id)}
          className="fin-tabular"
          style={{
            padding: '2px 8px',
            fontSize: '11px',
            cursor: 'pointer',
            borderTop: active ? '2px solid var(--fin-accent)' : '2px solid transparent',
            borderRight: '1px solid var(--fin-border)',
            color: active ? 'var(--fin-text)' : 'var(--fin-text-muted)',
            background: active ? 'var(--fin-bg)' : 'var(--fin-surface)',
            whiteSpace: 'nowrap'
          }}
        >
          {t.label}
          {onClose && (
            <button
              aria-label={`Close ${t.label}`}
              onClick={(e) => {
                e.stopPropagation();
                onClose(t.id);
              }}
              style={{ marginLeft: 6, background: 'transparent', border: 0, color: 'inherit', cursor: 'pointer' }}
            >
              ×
            </button>
          )}
        </div>
      );
    })}
  </div>
);

export const BreadcrumbTrail: React.FC<{
  items: string[];
  onSelect: (index: number) => void;
}> = ({ items, onSelect }) => (
  <nav aria-label="Drill-down breadcrumb" className="fin-tabular" style={{ fontSize: '10px', color: 'var(--fin-text-muted)', marginBottom: 4 }}>
    {items.map((item, i) => (
      <span key={`${item}-${i}`}>
        {i > 0 && ' / '}
        <button
          onClick={() => onSelect(i)}
          style={{ background: 'transparent', border: 0, color: 'var(--fin-accent)', cursor: 'pointer', font: 'inherit' }}
        >
          {item}
        </button>
      </span>
    ))}
  </nav>
);

export const AppLauncherGrid: React.FC<{
  items: Array<{ id: string; label: string; shortcut?: string }>;
  onLaunch: (id: string) => void;
}> = ({ items, onLaunch }) => (
  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(120px, 1fr))', gap: '4px' }}>
    {items.map((item) => (
      <button
        key={item.id}
        onClick={() => onLaunch(item.id)}
        style={{
          textAlign: 'left',
          background: 'var(--fin-surface-elevated)',
          border: '1px solid var(--fin-border)',
          color: 'var(--fin-text)',
          padding: '6px',
          cursor: 'pointer'
        }}
      >
        <div className="fin-tabular" style={{ fontSize: '11px', color: 'var(--fin-accent)' }}>{item.label}</div>
        {item.shortcut && <div style={{ fontSize: '10px', color: 'var(--fin-text-muted)' }}>{item.shortcut}</div>}
      </button>
    ))}
  </div>
);

export const MnemonicBadge: React.FC<{ code: string }> = ({ code }) => (
  <span className="fin-tabular" style={{ padding: '1px 5px', border: '1px solid var(--fin-accent)', color: 'var(--fin-accent)', fontSize: '10px' }}>
    {code}
  </span>
);

export const Fdc3ChannelDot: React.FC<{
  channel: 'red' | 'blue' | 'green' | 'amber';
  onClick?: () => void;
}> = ({ channel, onClick }) => (
  <button
    aria-label={`FDC3 channel ${channel}`}
    onClick={onClick}
    style={{
      width: 9,
      height: 9,
      borderRadius: '50%',
      border: 0,
      background: `var(--fin-fdc3-${channel})`,
      cursor: 'pointer'
    }}
  />
);

export const ContextPill: React.FC<{
  ticker: string;
  channel: 'red' | 'blue' | 'green' | 'amber';
}> = ({ ticker, channel }) => (
  <span className="fin-tabular" style={{ display: 'inline-flex', alignItems: 'center', gap: 4, fontSize: '10px', padding: '1px 6px', border: '1px solid var(--fin-border)' }}>
    <span style={{ width: 6, height: 6, borderRadius: '50%', background: `var(--fin-fdc3-${channel})` }} />
    {ticker}
  </span>
);

export const ShortcutHint: React.FC<{ keys: string }> = ({ keys }) => (
  <kbd className="fin-tabular" style={{ fontSize: '10px', padding: '1px 4px', border: '1px solid var(--fin-border)', color: 'var(--fin-text-muted)' }}>
    {keys}
  </kbd>
);
