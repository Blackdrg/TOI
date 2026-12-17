import React, { useMemo, useState } from 'react';

export interface GridColumn<T> {
  key: keyof T & string;
  label: string;
  numeric?: boolean;
}

export function HighDensityGrid<T extends { id: string }>({
  rows,
  columns,
  rowHeight = 20,
  viewportHeight = 240,
  obliqueHeaders = true,
  onRowSelect
}: {
  rows: T[];
  columns: GridColumn<T>[];
  rowHeight?: number;
  viewportHeight?: number;
  obliqueHeaders?: boolean;
  onRowSelect?: (row: T) => void;
}) {
  const [scrollTop, setScrollTop] = useState(0);
  const [cursor, setCursor] = useState(0);

  const visibleCount = Math.ceil(viewportHeight / rowHeight) + 4;
  const startIdx = Math.max(0, Math.floor(scrollTop / rowHeight));
  const endIdx = Math.min(rows.length, startIdx + visibleCount);

  const slice = useMemo(() => rows.slice(startIdx, endIdx), [rows, startIdx, endIdx]);

  return (
    <div
      role="grid"
      tabIndex={0}
      aria-rowcount={rows.length}
      onScroll={(e) => setScrollTop(e.currentTarget.scrollTop)}
      onKeyDown={(e) => {
        if (e.key === 'ArrowDown' || e.key === 'j') {
          e.preventDefault();
          setCursor((c) => Math.min(rows.length - 1, c + 1));
        } else if (e.key === 'ArrowUp' || e.key === 'k') {
          e.preventDefault();
          setCursor((c) => Math.max(0, c - 1));
        } else if (e.key === 'Enter' && rows[cursor] && onRowSelect) {
          onRowSelect(rows[cursor]);
        }
      }}
      style={{ height: viewportHeight, overflow: 'auto', position: 'relative', outline: 'none' }}
    >
      <div style={{ height: rows.length * rowHeight, position: 'relative' }}>
        <table style={{ width: '100%', borderCollapse: 'collapse', position: 'absolute', top: startIdx * rowHeight, left: 0 }}>
          <thead>
            <tr>
              {columns.map((c) => (
                <th key={c.key} style={{ textAlign: c.numeric ? 'right' : 'left', borderBottom: '1px solid var(--fin-border)', padding: 'var(--fin-cell-pad)' }}>
                  {obliqueHeaders ? <ObliqueHeaderCell label={c.label} /> : c.label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {slice.map((row, i) => {
              const absIdx = startIdx + i;
              const selected = absIdx === cursor;
              return (
                <tr
                  key={row.id}
                  aria-selected={selected}
                  onClick={() => {
                    setCursor(absIdx);
                    onRowSelect?.(row);
                  }}
                  style={{
                    height: rowHeight,
                    background: selected ? 'var(--fin-surface-elevated)' : 'transparent',
                    borderBottom: '1px solid var(--fin-border-subtle)'
                  }}
                >
                  {columns.map((c) => (
                    <td
                      key={c.key}
                      className={c.numeric ? 'fin-tabular' : undefined}
                      style={{ textAlign: c.numeric ? 'right' : 'left', padding: 'var(--fin-cell-pad)' }}
                    >
                      {String(row[c.key] ?? '')}
                    </td>
                  ))}
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}

export const ObliqueHeaderCell: React.FC<{ label: string }> = ({ label }) => (
  <span className="fin-oblique-header">{label}</span>
);

export const TabularNumber: React.FC<{ value: number; decimals?: number }> = ({ value, decimals = 2 }) => (
  <span className="fin-tabular">{value.toLocaleString('en-US', { minimumFractionDigits: decimals, maximumFractionDigits: decimals })}</span>
);

export const PriceTickCell: React.FC<{ price: number; direction: 'up' | 'down' | 'flat' }> = ({ price, direction }) => {
  const color = direction === 'up' ? 'var(--fin-tick-up)' : direction === 'down' ? 'var(--fin-tick-down)' : 'var(--fin-tick-flat)';
  return <span className={`fin-tabular ${direction === 'up' ? 'fin-tick-flash-up' : direction === 'down' ? 'fin-tick-flash-down' : ''}`} style={{ color }}>{price.toFixed(2)}</span>;
};

export const DeltaBadge: React.FC<{ delta: number }> = ({ delta }) => (
  <span className="fin-tabular" style={{ color: delta >= 0 ? 'var(--fin-tick-up)' : 'var(--fin-tick-down)' }}>
    {delta >= 0 ? '+' : ''}
    {delta.toFixed(2)}%
  </span>
);

export const KeyValueRow: React.FC<{ label: string; value: string }> = ({ label, value }) => (
  <div style={{ display: 'flex', justifyContent: 'space-between', padding: '2px 0', borderBottom: '1px solid var(--fin-border-subtle)' }}>
    <span style={{ color: 'var(--fin-text-muted)' }}>{label}</span>
    <span className="fin-tabular">{value}</span>
  </div>
);

export const AuditHashBadge: React.FC<{ hash: string; verified: boolean }> = ({ hash, verified }) => (
  <span className="fin-tabular" style={{ fontSize: '10px', color: verified ? 'var(--fin-status-ok)' : 'var(--fin-status-breach)' }}>
    #{hash.slice(0, 8)} {verified ? 'VERIFIED' : 'BROKEN'}
  </span>
);

export const StaleDataBadge: React.FC<{ gapCount: number }> = ({ gapCount }) => (
  <span className="fin-tabular" style={{ fontSize: '10px', padding: '1px 5px', border: '1px solid var(--fin-status-stale)', color: 'var(--fin-status-stale)' }}>
    STALE (GAP {gapCount})
  </span>
);

export const EmptyState: React.FC<{ message: string }> = ({ message }) => (
  <div style={{ padding: 12, textAlign: 'center', color: 'var(--fin-text-muted)', fontSize: '11px' }}>{message}</div>
);

export const SkeletonRow: React.FC<{ columns?: number }> = ({ columns = 4 }) => (
  <div style={{ display: 'grid', gridTemplateColumns: `repeat(${columns}, 1fr)`, gap: 4, padding: '3px 0' }}>
    {Array.from({ length: columns }, (_, i) => (
      <div key={i} style={{ height: 10, background: 'var(--fin-surface-elevated)' }} />
    ))}
  </div>
);
