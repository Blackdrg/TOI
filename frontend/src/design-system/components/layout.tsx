import React from 'react';

export type TerminalTheme = 'obsidian' | 'slate' | 'amber';
export type TerminalDensity = 'compact' | 'standard' | 'comfort';

export const TerminalShell: React.FC<{
  theme?: TerminalTheme;
  density?: TerminalDensity;
  children: React.ReactNode;
}> = ({ theme = 'obsidian', density = 'compact', children }) => (
  <div
    data-theme={theme}
    data-density={density}
    style={{
      background: 'var(--fin-bg)',
      color: 'var(--fin-text)',
      fontFamily: 'var(--fin-font-sans)',
      fontSize: 'var(--fin-font-size)',
      minHeight: '100vh',
      display: 'flex',
      flexDirection: 'column'
    }}
  >
    {children}
  </div>
);

export const PanelFrame: React.FC<{
  title: string;
  focused?: boolean;
  rightSlot?: React.ReactNode;
  children: React.ReactNode;
}> = ({ title, focused = false, rightSlot, children }) => (
  <section
    aria-label={title}
    style={{
      background: 'var(--fin-bg)',
      border: `1px solid ${focused ? 'var(--fin-accent)' : 'var(--fin-border)'}`,
      display: 'flex',
      flexDirection: 'column',
      overflow: 'hidden',
      minWidth: 0
    }}
  >
    <header
      style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        background: 'var(--fin-surface)',
        borderBottom: '1px solid var(--fin-border)',
        height: 'var(--fin-header-height)',
        padding: '0 6px',
        fontFamily: 'var(--fin-font-mono)',
        fontSize: '11px'
      }}
    >
      <span>{title}</span>
      {rightSlot}
    </header>
    <div style={{ flex: 1, overflow: 'auto', padding: '4px 6px' }}>{children}</div>
  </section>
);

export const SplitPane: React.FC<{
  direction?: 'horizontal' | 'vertical';
  left: React.ReactNode;
  right: React.ReactNode;
}> = ({ direction = 'horizontal', left, right }) => (
  <div
    style={{
      display: 'grid',
      gap: '1px',
      background: 'var(--fin-border)',
      flex: 1,
      gridTemplateColumns: direction === 'horizontal' ? '1fr 1fr' : '1fr',
      gridTemplateRows: direction === 'vertical' ? '1fr 1fr' : '1fr'
    }}
  >
    {left}
    {right}
  </div>
);

export const HairlineDivider: React.FC = () => (
  <hr style={{ border: 0, borderTop: '1px solid var(--fin-border)', margin: '4px 0' }} />
);

export const ToolbarStrip: React.FC<{ children: React.ReactNode }> = ({ children }) => (
  <div
    style={{
      display: 'flex',
      alignItems: 'center',
      gap: '6px',
      padding: '4px 8px',
      background: 'var(--fin-surface)',
      borderBottom: '1px solid var(--fin-border)'
    }}
  >
    {children}
  </div>
);

export const StatusFooter: React.FC<{ left: string; right: string }> = ({ left, right }) => (
  <footer
    className="fin-tabular"
    style={{
      display: 'flex',
      justifyContent: 'space-between',
      padding: '2px 8px',
      fontSize: '10px',
      background: 'var(--fin-surface)',
      borderTop: '1px solid var(--fin-border)',
      color: 'var(--fin-text-muted)'
    }}
  >
    <span>{left}</span>
    <span>{right}</span>
  </footer>
);

export const DrawerPane: React.FC<{
  open: boolean;
  title: string;
  children: React.ReactNode;
}> = ({ open, title, children }) =>
  open ? (
    <aside
      aria-label={title}
      style={{
        position: 'fixed',
        right: 0,
        top: 32,
        bottom: 22,
        width: 360,
        background: 'var(--fin-surface)',
        borderLeft: '1px solid var(--fin-accent)',
        padding: 8,
        zIndex: 30
      }}
    >
      <div style={{ fontFamily: 'var(--fin-font-mono)', fontSize: 11, marginBottom: 6 }}>{title}</div>
      {children}
    </aside>
  ) : null;

export const ModalOverlay: React.FC<{
  open: boolean;
  title: string;
  children: React.ReactNode;
}> = ({ open, title, children }) =>
  open ? (
    <div
      role="dialog"
      aria-label={title}
      style={{
        position: 'fixed',
        inset: 0,
        background: 'rgba(0,0,0,0.75)',
        display: 'grid',
        placeItems: 'center',
        zIndex: 40
      }}
    >
      <div style={{ background: 'var(--fin-surface)', border: '1px solid var(--fin-border)', padding: 12, minWidth: 320 }}>
        <div style={{ fontFamily: 'var(--fin-font-mono)', marginBottom: 8 }}>{title}</div>
        {children}
      </div>
    </div>
  ) : null;

export const BannerAlert: React.FC<{
  tone: 'ok' | 'warn' | 'breach';
  message: string;
}> = ({ tone, message }) => {
  const colorMap = {
    ok: 'var(--fin-status-ok)',
    warn: 'var(--fin-status-warn)',
    breach: 'var(--fin-status-breach)'
  };
  return (
    <div
      role="status"
      className="fin-tabular"
      style={{
        padding: '3px 8px',
        borderBottom: `1px solid ${colorMap[tone]}`,
        color: colorMap[tone],
        background: 'var(--fin-surface-elevated)',
        fontSize: '11px'
      }}
    >
      {message}
    </div>
  );
};
