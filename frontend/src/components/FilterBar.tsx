import React, { useCallback, useEffect, useState } from 'react';

export interface FilterBarState {
  search: string;
  dateFrom: string;
  dateTo: string;
  sortBy: string;
  sortDir: 'asc' | 'desc';
  filters: Record<string, string>;
}

export interface FilterOption {
  key: string;
  label: string;
  options: { value: string; label: string }[];
}

interface FilterBarProps {
  sortOptions?: { value: string; label: string }[];
  filterOptions?: FilterOption[];
  onChange: (state: FilterBarState) => void;
  urlPrefix?: string;
}

function readStateFromUrl(prefix: string, filterKeys: string[]): FilterBarState {
  const params = new URLSearchParams(window.location.search);
  const p = (k: string) => (prefix ? `${prefix}_${k}` : k);
  const filters: Record<string, string> = {};
  for (const key of filterKeys) {
    const val = params.get(p(`f_${key}`));
    if (val) filters[key] = val;
  }
  return {
    search: params.get(p('q')) ?? '',
    dateFrom: params.get(p('from')) ?? '',
    dateTo: params.get(p('to')) ?? '',
    sortBy: params.get(p('sort')) ?? '',
    sortDir: params.get(p('dir')) === 'desc' ? 'desc' : 'asc',
    filters,
  };
}

function writeStateToUrl(prefix: string, state: FilterBarState): void {
  const params = new URLSearchParams(window.location.search);
  const p = (k: string) => (prefix ? `${prefix}_${k}` : k);

  const setOrDelete = (key: string, val: string) => {
    if (val) params.set(key, val);
    else params.delete(key);
  };

  setOrDelete(p('q'), state.search);
  setOrDelete(p('from'), state.dateFrom);
  setOrDelete(p('to'), state.dateTo);
  setOrDelete(p('sort'), state.sortBy);
  setOrDelete(p('dir'), state.sortBy ? state.sortDir : '');

  for (const [k, v] of Object.entries(state.filters)) {
    setOrDelete(p(`f_${k}`), v);
  }

  const nextSearch = params.toString();
  const nextUrl = `${window.location.pathname}${nextSearch ? `?${nextSearch}` : ''}${window.location.hash}`;
  window.history.replaceState(null, '', nextUrl);
}

export const FilterBar: React.FC<FilterBarProps> = ({
  sortOptions = [],
  filterOptions = [],
  onChange,
  urlPrefix = '',
}) => {
  const filterKeys = filterOptions.map((f) => f.key);
  const [state, setState] = useState<FilterBarState>(() => readStateFromUrl(urlPrefix, filterKeys));

  const update = useCallback(
    (patch: Partial<FilterBarState>) => {
      setState((prev) => {
        const next = { ...prev, ...patch };
        writeStateToUrl(urlPrefix, next);
        onChange(next);
        return next;
      });
    },
    [onChange, urlPrefix],
  );

  useEffect(() => {
    const onPopState = () => {
      const synced = readStateFromUrl(urlPrefix, filterKeys);
      setState(synced);
      onChange(synced);
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, [urlPrefix, filterKeys.join(','), onChange]);

  return (
    <div
      data-testid="filter-bar"
      style={{
        display: 'flex',
        flexWrap: 'wrap',
        gap: 8,
        alignItems: 'center',
        padding: '8px 12px',
        background: 'var(--surface-panel)',
        border: '1px solid var(--border-subtle)',
        borderRadius: 6,
      }}
    >
      <input
        type="search"
        aria-label="Search"
        placeholder="Search..."
        className="fin-input"
        value={state.search}
        onChange={(e) => update({ search: e.target.value })}
        style={{ minWidth: 180 }}
      />

      <input
        type="date"
        aria-label="Date From"
        className="fin-input"
        value={state.dateFrom}
        onChange={(e) => update({ dateFrom: e.target.value })}
      />

      <input
        type="date"
        aria-label="Date To"
        className="fin-input"
        value={state.dateTo}
        onChange={(e) => update({ dateTo: e.target.value })}
      />

      {filterOptions.map((opt) => (
        <select
          key={opt.key}
          aria-label={opt.label}
          className="fin-input"
          value={state.filters[opt.key] ?? ''}
          onChange={(e) =>
            update({ filters: { ...state.filters, [opt.key]: e.target.value } })
          }
        >
          <option value="">All {opt.label}</option>
          {opt.options.map((o) => (
            <option key={o.value} value={o.value}>
              {o.label}
            </option>
          ))}
        </select>
      ))}

      {sortOptions.length > 0 && (
        <>
          <select
            aria-label="Sort By"
            className="fin-input"
            value={state.sortBy}
            onChange={(e) => update({ sortBy: e.target.value })}
          >
            <option value="">Default Sort</option>
            {sortOptions.map((s) => (
              <option key={s.value} value={s.value}>
                {s.label}
              </option>
            ))}
          </select>
          <button
            type="button"
            className="fin-btn"
            aria-label="Toggle Sort Direction"
            onClick={() => update({ sortDir: state.sortDir === 'asc' ? 'desc' : 'asc' })}
          >
            {state.sortDir === 'asc' ? 'ASC' : 'DESC'}
          </button>
        </>
      )}
    </div>
  );
};
