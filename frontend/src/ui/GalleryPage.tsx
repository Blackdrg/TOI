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

export const GalleryPage: React.FC = () => {
  const [theme, setTheme] = useState<(typeof WORKSPACE_THEMES)[number]>('alerts');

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
            Section 5.1 Workspace Themes &amp; Section 5.2 Core States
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
          <div style={{ fontWeight: 600, marginBottom: 8 }}>Badges &amp; Marks</div>
          <div style={{ display: 'flex', gap: 8 }}>
            <StaleMark />
            <SimulatedMark />
          </div>
        </div>

        <div style={{ padding: 12, background: 'var(--surface-panel)', border: '1px solid var(--border-subtle)', borderRadius: 6 }}>
          <div style={{ fontWeight: 600, marginBottom: 8 }}>Skeleton</div>
          <Skeleton height={20} />
        </div>

        <EmptyState title="No records" reason="Apply a different filter or create a new item." actionLabel="Reset" onAction={() => {}} />
        <ErrorState message="Sample connection timeout." supportRef="ERR-1001" onRetry={() => {}} />
        <PermissionDenied roleRequired="COMPLIANCE_OFFICER" />
      </div>
    </div>
  );
};
