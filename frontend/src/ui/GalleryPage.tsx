import React, { useState } from 'react';
import { EmptyState, ErrorState, PermissionDenied, SimulatedMark, Skeleton, StaleMark } from './States';

const WORKSPACE_THEMES = [
  'alerts',
  'recon',
  'var',
  'execution',
  'portfolio',
  'overview',
  'riskmatrix',
  'research',
  'dashboard',
] as const;

const STATUS_PILLS = [
  { label: 'FILLED', bg: 'rgba(16, 185, 129, 0.16)', color: '#10b981' },
  { label: 'PARTIAL', bg: 'rgba(245, 158, 11, 0.16)', color: '#f59e0b' },
  { label: 'BREAK', bg: 'rgba(239, 68, 68, 0.16)', color: '#ef4444' },
  { label: 'ESCALATED', bg: 'rgba(139, 92, 246, 0.16)', color: '#8b5cf6' },
] as const;

export const GalleryPage: React.FC = () => {
  const [theme, setTheme] = useState<(typeof WORKSPACE_THEMES)[number]>('alerts');
  const [modalOpen, setModalOpen] = useState(false);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [sampleAmount, setSampleAmount] = useState('1250450.75');

  const parsedAmount = Number.isFinite(Number(sampleAmount)) ? Number(sampleAmount) : 0;

  return (
    <div
      data-workspace-theme={theme}
      data-testid="page-gallery"
      style={{ padding: 24, background: 'var(--surface-base)', color: 'var(--text-primary)', minHeight: '100%' }}
    >
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <div>
          <h2 style={{ margin: 0 }}>TOI Component Gallery</h2>
          <div style={{ fontSize: 12, color: 'var(--text-secondary)' }}>
            Section 5.1 Workspace Themes &amp; Section 5.2 Core Primitives
          </div>
        </div>
        <select
          aria-label="Gallery Workspace Theme"
          className="fin-input"
          value={theme}
          onChange={(e) => setTheme(e.target.value as (typeof WORKSPACE_THEMES)[number])}
        >
          {WORKSPACE_THEMES.map((t) => (
            <option key={t} value={t}>
              {t}
            </option>
          ))}
        </select>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: 16 }}>
        <div style={{ padding: 12, background: 'var(--surface-panel)', border: '1px solid var(--border-subtle)', borderRadius: 6 }}>
          <div style={{ fontWeight: 600, marginBottom: 8 }}>Badges &amp; Status Pills</div>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
            <StaleMark />
            <SimulatedMark />
            {STATUS_PILLS.map((pill) => (
              <span
                key={pill.label}
                style={{
                  fontSize: 11,
                  fontWeight: 600,
                  padding: '2px 8px',
                  borderRadius: 4,
                  background: pill.bg,
                  color: pill.color,
                }}
              >
                {pill.label}
              </span>
            ))}
          </div>
        </div>

        <div style={{ padding: 12, background: 'var(--surface-panel)', border: '1px solid var(--border-subtle)', borderRadius: 6 }}>
          <div style={{ fontWeight: 600, marginBottom: 8 }}>Financial Numeric Formatters</div>
          <input
            aria-label="Sample Amount"
            className="fin-input"
            value={sampleAmount}
            onChange={(e) => setSampleAmount(e.target.value)}
            style={{ width: '100%', marginBottom: 8 }}
          />
          <div style={{ fontFamily: 'var(--font-mono)', fontSize: 12, display: 'grid', gap: 4 }}>
            <div>USD: {new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(parsedAmount)}</div>
            <div>BPS: {(parsedAmount / 10000).toFixed(2)} bps</div>
            <div style={{ color: parsedAmount >= 0 ? '#10b981' : '#ef4444' }}>
              Signed P&amp;L: {parsedAmount >= 0 ? '+' : ''}{parsedAmount.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </div>
          </div>
        </div>

        <div style={{ padding: 12, background: 'var(--surface-panel)', border: '1px solid var(--border-subtle)', borderRadius: 6 }}>
          <div style={{ fontWeight: 600, marginBottom: 8 }}>Interactive Modal &amp; Drawer</div>
          <div style={{ display: 'flex', gap: 8 }}>
            <button type="button" className="fin-btn fin-btn-primary" onClick={() => setModalOpen(true)}>
              Open Modal
            </button>
            <button type="button" className="fin-btn" onClick={() => setDrawerOpen(true)}>
              Open Drawer
            </button>
          </div>
        </div>

        <div style={{ padding: 12, background: 'var(--surface-panel)', border: '1px solid var(--border-subtle)', borderRadius: 6 }}>
          <div style={{ fontWeight: 600, marginBottom: 8 }}>Skeleton</div>
          <Skeleton height={20} />
        </div>

        <EmptyState title="No records" reason="Apply a different filter or create a new item." actionLabel="Reset" onAction={() => {}} />
        <ErrorState message="Failed to load risk matrix" onRetry={() => {}} />
        <PermissionDenied roleRequired="OPS_CHECKER" />
      </div>

      {modalOpen && (
        <div role="dialog" aria-label="Gallery Modal" style={{ position: 'fixed', inset: 0, background: 'rgba(0,0,0,0.55)', display: 'grid', placeItems: 'center', zIndex: 50 }}>
          <div style={{ background: 'var(--surface-panel)', border: '1px solid var(--border-subtle)', borderRadius: 8, padding: 20, width: 360 }}>
            <h3 style={{ marginTop: 0 }}>Confirm Action</h3>
            <p style={{ fontSize: 13, color: 'var(--text-secondary)' }}>Live modal primitive preview.</p>
            <button type="button" className="fin-btn fin-btn-primary" onClick={() => setModalOpen(false)}>Close Modal</button>
          </div>
        </div>
      )}

      {drawerOpen && (
        <aside aria-label="Gallery Drawer" style={{ position: 'fixed', top: 0, right: 0, bottom: 0, width: 320, background: 'var(--surface-panel)', borderLeft: '1px solid var(--border-subtle)', padding: 20, zIndex: 50 }}>
          <h3 style={{ marginTop: 0 }}>Inspection Drawer</h3>
          <p style={{ fontSize: 13, color: 'var(--text-secondary)' }}>Live side drawer primitive preview.</p>
          <button type="button" className="fin-btn" onClick={() => setDrawerOpen(false)}>Close Drawer</button>
        </aside>
      )}
    </div>
  );
};
