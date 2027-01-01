import React, { useMemo, useState } from 'react';

export interface DataTableColumn<T> {
  key: string;
  header: string;
  align?: 'left' | 'right';
  render: (row: T) => React.ReactNode;
}

export interface SavedViewPreset {
  id: string;
  name: string;
  visibleColumns: string[];
  isDefault?: boolean;
}

interface DataTableProps<T> {
  tableId: string;
  tenantScope?: string;
  columns: DataTableColumn<T>[];
  rows: T[];
  rowKey: (row: T) => string;
  onExport?: (format: 'csv' | 'xlsx', visibleColumns: string[]) => void;
  emptyMessage?: string;
}

function storageKey(tenantScope: string, tableId: string): string {
  return `toi:saved_views:${tenantScope}:${tableId}`;
}

function loadSavedViews(tenantScope: string, tableId: string): SavedViewPreset[] {
  try {
    const raw = window.localStorage.getItem(storageKey(tenantScope, tableId));
    return raw ? (JSON.parse(raw) as SavedViewPreset[]) : [];
  } catch {
    return [];
  }
}

export function DataTable<T>({
  tableId,
  tenantScope = 'default',
  columns,
  rows,
  rowKey,
  onExport,
  emptyMessage = 'No records found.',
}: DataTableProps<T>) {
  const allKeys = useMemo(() => columns.map((c) => c.key), [columns]);
  const [views, setViews] = useState<SavedViewPreset[]>(() => loadSavedViews(tenantScope, tableId));
  const defaultView = views.find((v) => v.isDefault);
  const [activeViewId, setActiveViewId] = useState<string>(defaultView?.id ?? '');
  const [visibleKeys, setVisibleKeys] = useState<string[]>(
    defaultView?.visibleColumns ?? allKeys,
  );
  const [newViewName, setNewViewName] = useState('');

  const persistViews = (next: SavedViewPreset[]) => {
    setViews(next);
    try {
      window.localStorage.setItem(storageKey(tenantScope, tableId), JSON.stringify(next));
    } catch {
      // Ignore storage quota errors
    }
  };

  const handleSaveView = () => {
    const trimmed = newViewName.trim();
    if (!trimmed) return;
    const preset: SavedViewPreset = {
      id: `view-${Date.now()}`,
      name: trimmed,
      visibleColumns: visibleKeys,
      isDefault: views.length === 0,
    };
    const next = [...views, preset];
    persistViews(next);
    setActiveViewId(preset.id);
    setNewViewName('');
  };

  const handleSelectView = (id: string) => {
    setActiveViewId(id);
    const found = views.find((v) => v.id === id);
    if (found) {
      setVisibleKeys(found.visibleColumns);
    } else {
      setVisibleKeys(allKeys);
    }
  };

  const handleSetDefault = () => {
    if (!activeViewId) return;
    persistViews(views.map((v) => ({ ...v, isDefault: v.id === activeViewId })));
  };

  const handleDeleteView = () => {
    if (!activeViewId) return;
    const next = views.filter((v) => v.id !== activeViewId);
    persistViews(next);
    setActiveViewId('');
    setVisibleKeys(allKeys);
  };

  const toggleColumn = (key: string) => {
    setVisibleKeys((prev) =>
      prev.includes(key) ? (prev.length > 1 ? prev.filter((k) => k !== key) : prev) : [...prev, key],
    );
  };

  const activeColumns = columns.filter((c) => visibleKeys.includes(c.key));

  return (
    <div data-testid={`data-table-${tableId}`} style={{ display: 'grid', gap: 8 }}>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, alignItems: 'center', justifyContent: 'space-between' }}>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, alignItems: 'center' }}>
          <select
            aria-label="Saved Views"
            className="fin-input"
            value={activeViewId}
            onChange={(e) => handleSelectView(e.target.value)}
          >
            <option value="">Default View</option>
            {views.map((v) => (
              <option key={v.id} value={v.id}>
                {v.name}{v.isDefault ? ' (Default)' : ''}
              </option>
            ))}
          </select>
          <input
            aria-label="New View Name"
            placeholder="View name..."
            className="fin-input"
            value={newViewName}
            onChange={(e) => setNewViewName(e.target.value)}
            style={{ width: 130 }}
          />
          <button type="button" className="fin-btn" onClick={handleSaveView}>
            Save View
          </button>
          {activeViewId && (
            <>
              <button type="button" className="fin-btn" onClick={handleSetDefault}>
                Set Default
              </button>
              <button type="button" className="fin-btn" onClick={handleDeleteView}>
                Delete View
              </button>
            </>
          )}
        </div>

        <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
          {columns.map((c) => (
            <label key={c.key} style={{ fontSize: 11, display: 'inline-flex', alignItems: 'center', gap: 4 }}>
              <input
                type="checkbox"
                checked={visibleKeys.includes(c.key)}
                onChange={() => toggleColumn(c.key)}
              />
              {c.header}
            </label>
          ))}
          {onExport && (
            <>
              <button type="button" className="fin-btn" onClick={() => onExport('csv', visibleKeys)}>
                Export CSV
              </button>
              <button type="button" className="fin-btn" onClick={() => onExport('xlsx', visibleKeys)}>
                Export XLSX
              </button>
            </>
          )}
        </div>
      </div>

      <div style={{ overflowX: 'auto', border: '1px solid var(--border-subtle)', borderRadius: 6 }}>
        <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: 12 }}>
          <thead>
            <tr style={{ background: 'var(--surface-panel)', borderBottom: '1px solid var(--border-subtle)' }}>
              {activeColumns.map((col) => (
                <th
                  key={col.key}
                  style={{
                    padding: '6px 10px',
                    textAlign: col.align ?? 'left',
                    fontWeight: 600,
                    whiteSpace: 'nowrap',
                  }}
                >
                  {col.header}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.length === 0 ? (
              <tr>
                <td colSpan={activeColumns.length} style={{ padding: 16, textAlign: 'center', color: 'var(--text-secondary)' }}>
                  {emptyMessage}
                </td>
              </tr>
            ) : (
              rows.map((row) => (
                <tr key={rowKey(row)} style={{ borderBottom: '1px solid var(--border-subtle)' }}>
                  {activeColumns.map((col) => (
                    <td key={col.key} style={{ padding: '6px 10px', textAlign: col.align ?? 'left' }}>
                      {col.render(row)}
                    </td>
                  ))}
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
