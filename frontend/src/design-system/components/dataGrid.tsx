import React, { useMemo, useRef, useState } from 'react';
import {
  useReactTable,
  getCoreRowModel,
  getSortedRowModel,
  getFilteredRowModel,
  getGroupedRowModel,
  getExpandedRowModel,
  getPaginationRowModel,
  flexRender,
  type ColumnDef,
  type SortingState,
  type GroupingState,
  type ColumnPinningState,
  type VisibilityState,
} from '@tanstack/react-table';
import { useVirtualizer } from '@tanstack/react-virtual';

export interface GridColumn<T> {
  key: keyof T & string;
  label: string;
  numeric?: boolean;
  sparkline?: boolean;
}

export function HighDensityGrid<T extends { id: string }>({
  rows,
  columns,
  rowHeight = 22,
  viewportHeight = 240,
  obliqueHeaders = false,
  onRowSelect,
  enableToolbar = false,
  storageKey,
  pageSize,
}: {
  rows: T[];
  columns: GridColumn<T>[];
  rowHeight?: number;
  viewportHeight?: number;
  obliqueHeaders?: boolean;
  onRowSelect?: (row: T) => void;
  enableToolbar?: boolean;
  storageKey?: string;
  pageSize?: number;
}) {
  const [sorting, setSorting] = useState<SortingState>([]);
  const [grouping, setGrouping] = useState<GroupingState>([]);
  const [globalFilter, setGlobalFilter] = useState('');
  const [columnPinning, setColumnPinning] = useState<ColumnPinningState>({});
  const [columnVisibility, setColumnVisibility] = useState<VisibilityState>(() => {
    if (!storageKey || typeof localStorage === 'undefined') return {};
    try {
      const saved = localStorage.getItem(`toi_grid_cols_${storageKey}`);
      return saved ? JSON.parse(saved) : {};
    } catch {
      return {};
    }
  });
  const [cursor, setCursor] = useState(0);
  const parentRef = useRef<HTMLDivElement>(null);

  const columnDefs = useMemo<ColumnDef<T>[]>(
    () =>
      columns.map((c) => ({
        id: c.key,
        accessorKey: c.key,
        header: c.label,
        enableSorting: true,
        enableGrouping: true,
        enableResizing: true,
        cell: (info) => {
          const val = info.getValue();
          if (c.sparkline && Array.isArray(val)) {
            const nums = val.filter((n): n is number => typeof n === 'number');
            if (nums.length > 1) {
              const min = Math.min(...nums);
              const max = Math.max(...nums);
              const span = max - min || 1;
              const pts = nums
                .map((n, i) => `${(i / (nums.length - 1)) * 60},${14 - ((n - min) / span) * 12}`)
                .join(' ');
              return (
                <svg width="64" height="16" aria-label="sparkline">
                  <polyline fill="none" stroke="var(--accent-primary)" strokeWidth="1.4" points={pts} />
                </svg>
              );
            }
          }
          return String(val ?? '');
        },
      })),
    [columns]
  );

  const table = useReactTable({
    data: rows,
    columns: columnDefs,
    state: {
      sorting,
      grouping,
      globalFilter,
      columnPinning,
      columnVisibility,
    },
    onSortingChange: setSorting,
    onGroupingChange: setGrouping,
    onGlobalFilterChange: setGlobalFilter,
    onColumnPinningChange: setColumnPinning,
    onColumnVisibilityChange: (updater) => {
      const next = typeof updater === 'function' ? updater(columnVisibility) : updater;
      setColumnVisibility(next);
      if (storageKey && typeof localStorage !== 'undefined') {
        try {
          localStorage.setItem(`toi_grid_cols_${storageKey}`, JSON.stringify(next));
        } catch {
          // ignore storage quota errors
        }
      }
    },
    columnResizeMode: 'onChange',
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
    getFilteredRowModel: getFilteredRowModel(),
    getGroupedRowModel: getGroupedRowModel(),
    getExpandedRowModel: getExpandedRowModel(),
    ...(pageSize ? { getPaginationRowModel: getPaginationRowModel(), initialState: { pagination: { pageSize } } } : {}),
  });

  const tableRows = table.getRowModel().rows;

  const rowVirtualizer = useVirtualizer({
    count: tableRows.length,
    getScrollElement: () => parentRef.current,
    estimateSize: () => rowHeight,
    overscan: 6,
  });

  const exportCsv = () => {
    const headers = columns.map((c) => c.label).join(',');
    const body = tableRows
      .map((r) =>
        columns
          .map((c) => `"${String(r.original[c.key] ?? '').replace(/"/g, '""')}"`)
          .join(',')
      )
      .join('\n');
    const blob = new Blob([`${headers}\n${body}`], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${storageKey ?? 'toi-export'}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div>
      {enableToolbar && (
        <div style={{ display: 'flex', gap: 6, marginBottom: 6, alignItems: 'center', flexWrap: 'wrap' }}>
          <input
            type="text"
            className="fin-input"
            placeholder="Filter rows..."
            value={globalFilter}
            onChange={(e) => setGlobalFilter(e.target.value)}
            style={{ width: 180 }}
          />
          <button type="button" className="fin-btn" onClick={exportCsv}>
            Export CSV
          </button>
          {pageSize && (
            <div style={{ display: 'flex', gap: 4, marginLeft: 'auto', alignItems: 'center' }}>
              <button type="button" className="fin-btn" onClick={() => table.previousPage()} disabled={!table.getCanPreviousPage()}>
                Prev
              </button>
              <span className="fin-tabular" style={{ fontSize: 11 }}>
                {table.getState().pagination.pageIndex + 1} / {Math.max(1, table.getPageCount())}
              </span>
              <button type="button" className="fin-btn" onClick={() => table.nextPage()} disabled={!table.getCanNextPage()}>
                Next
              </button>
            </div>
          )}
        </div>
      )}
      <div
        ref={parentRef}
        role="grid"
        tabIndex={0}
        aria-rowcount={tableRows.length}
        onKeyDown={(e) => {
          if (e.key === 'ArrowDown' || e.key === 'j') {
            e.preventDefault();
            setCursor((c) => Math.min(tableRows.length - 1, c + 1));
          } else if (e.key === 'ArrowUp' || e.key === 'k') {
            e.preventDefault();
            setCursor((c) => Math.max(0, c - 1));
          } else if (e.key === 'Enter' && tableRows[cursor] && onRowSelect) {
            onRowSelect(tableRows[cursor].original);
          }
        }}
        style={{ height: viewportHeight, overflow: 'auto', position: 'relative', outline: 'none' }}
      >
        <div style={{ height: rowVirtualizer.getTotalSize(), position: 'relative' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', tableLayout: 'fixed' }}>
            <thead style={{ position: 'sticky', top: 0, background: 'var(--surface-panel)', zIndex: 1 }}>
              {table.getHeaderGroups().map((hg) => (
                <tr key={hg.id}>
                  {hg.headers.map((header) => {
                    const colMeta = columns.find((c) => c.key === header.id);
                    const sorted = header.column.getIsSorted();
                    return (
                      <th
                        key={header.id}
                        onClick={header.column.getToggleSortingHandler()}
                        style={{
                          width: header.getSize(),
                          textAlign: colMeta?.numeric ? 'right' : 'left',
                          borderBottom: '1px solid var(--fin-border)',
                          padding: 'var(--fin-cell-pad)',
                          cursor: 'pointer',
                          userSelect: 'none',
                        }}
                      >
                        {obliqueHeaders ? (
                          <ObliqueHeaderCell label={String(header.column.columnDef.header ?? '')} />
                        ) : (
                          flexRender(header.column.columnDef.header, header.getContext())
                        )}
                        {sorted === 'asc' ? ' ▲' : sorted === 'desc' ? ' ▼' : ''}
                      </th>
                    );
                  })}
                </tr>
              ))}
            </thead>
            <tbody>
              {rowVirtualizer.getVirtualItems().map((vRow) => {
                const row = tableRows[vRow.index];
                if (!row) return null;
                const selected = vRow.index === cursor;
                return (
                  <tr
                    key={row.id}
                    aria-selected={selected}
                    onClick={() => {
                      setCursor(vRow.index);
                      onRowSelect?.(row.original);
                    }}
                    style={{
                      height: rowHeight,
                      background: selected ? 'var(--fin-surface-elevated)' : 'transparent',
                      borderBottom: '1px solid var(--fin-border-subtle)',
                    }}
                  >
                    {row.getVisibleCells().map((cell) => {
                      const colMeta = columns.find((c) => c.key === cell.column.id);
                      return (
                        <td
                          key={cell.id}
                          className={colMeta?.numeric ? 'fin-tabular' : undefined}
                          style={{
                            textAlign: colMeta?.numeric ? 'right' : 'left',
                            padding: 'var(--fin-cell-pad)',
                            overflow: 'hidden',
                            textOverflow: 'ellipsis',
                            whiteSpace: 'nowrap',
                          }}
                        >
                          {flexRender(cell.column.columnDef.cell, cell.getContext())}
                        </td>
                      );
                    })}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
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
