import React, { useEffect, useRef, useState } from 'react';

export interface ChartCardProps {
  title: string;
  subtitle?: string;
  /** Optional toolbar controls (timeframe selector, chart-type switcher, etc.) */
  actions?: React.ReactNode;
  /** Render prop receiving measured container dimensions */
  children: (size: { width: number; height: number }) => React.ReactNode;
  minHeight?: number;
  loading?: boolean;
  empty?: boolean;
  emptyMessage?: string;
  className?: string;
}

/**
 * Unified responsive container for all financial, statistical, and 3D charts.
 * Uses ResizeObserver to pass exact pixel dimensions to underlying Canvas/WebGL/SVG engines.
 */
export const ChartCard: React.FC<ChartCardProps> = ({
  title,
  subtitle,
  actions,
  children,
  minHeight = 280,
  loading = false,
  empty = false,
  emptyMessage = 'No data available',
  className = '',
}) => {
  const bodyRef = useRef<HTMLDivElement>(null);
  const [size, setSize] = useState({ width: 0, height: minHeight });

  useEffect(() => {
    const el = bodyRef.current;
    if (!el || typeof ResizeObserver === 'undefined') return;

    const observer = new ResizeObserver((entries) => {
      for (const entry of entries) {
        const { width, height } = entry.contentRect;
        if (width > 0 && height > 0) {
          setSize({ width: Math.floor(width), height: Math.floor(height) });
        }
      }
    });
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  return (
    <section
      className={className}
      aria-label={title}
      style={{
        display: 'flex',
        flexDirection: 'column',
        background: 'var(--fin-surface, #111827)',
        border: '1px solid var(--fin-border, #1f2937)',
        borderRadius: 6,
        overflow: 'hidden',
      }}
    >
      <header
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 8,
          padding: '8px 12px',
          borderBottom: '1px solid var(--fin-border, #1f2937)',
          background: 'var(--fin-surface-elevated, #1f2937)',
        }}
      >
        <div style={{ minWidth: 0 }}>
          <div style={{ fontSize: 12, fontWeight: 600, color: 'var(--fin-text, #f9fafb)' }}>{title}</div>
          {subtitle && (
            <div style={{ fontSize: 10, color: 'var(--fin-text-muted, #9ca3af)' }}>{subtitle}</div>
          )}
        </div>
        {actions && <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>{actions}</div>}
      </header>

      <div
        ref={bodyRef}
        style={{
          position: 'relative',
          flex: 1,
          minHeight,
          width: '100%',
        }}
      >
        {loading ? (
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              height: '100%',
              minHeight,
              fontSize: 12,
              color: 'var(--fin-text-muted, #9ca3af)',
            }}
          >
            Loading chart…
          </div>
        ) : empty ? (
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              height: '100%',
              minHeight,
              fontSize: 12,
              color: 'var(--fin-text-muted, #9ca3af)',
            }}
          >
            {emptyMessage}
          </div>
        ) : (
          size.width > 0 && children(size)
        )}
      </div>
    </section>
  );
};
