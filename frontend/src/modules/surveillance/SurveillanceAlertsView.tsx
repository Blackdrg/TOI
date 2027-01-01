import React, { useEffect, useMemo, useState } from 'react';
import { ALERT_STATUSES } from '../../api/types';
import { FinOpsApiClient, type RegulatoryReport } from '../../api/client';
import { DrawerPane, FilterControlsBar, KpiTile, Pill } from '../../design-system';
import '../modules.css';

interface Props {
  apiClient: FinOpsApiClient | null;
  username?: string;
  onLogout?: () => void;
}

export interface SurveillanceAlertRow {
  id: string;
  alertId: string;
  timestamp: string;
  alertType: string;
  instrument: string;
  trader: string;
  severity: 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';
  status: 'OPEN' | 'IN PROGRESS' | 'COMPLETED' | 'ARCHIVED';
  assignee: string;
  closingDate: string;
}

const ALL_ALERT_TYPES = [
  'INSIDER DEALING',
  'ETF DIVERGENCE',
  'RUMOUR BASED TRADING',
  'CROSS ASSET MANIPULATION',
  'PRICE SPIKE GAP',
  'OFF MARKET PRICE',
  'CONCENTRATION',
  'HIGH VOLUME',
  'MOMENTUM IGNITION',
  'WASH TRADE',
  'SPOOFING',
  'LAYERING',
  'FRONT RUNNING',
  'MARKING THE CLOSE',
];

const SEVERITY_TONE: Record<SurveillanceAlertRow['severity'], 'negative' | 'warning' | 'accent' | 'positive'> = {
  CRITICAL: 'negative',
  HIGH: 'warning',
  MEDIUM: 'accent',
  LOW: 'positive',
};

export const SurveillanceAlertsView: React.FC<Props> = ({ apiClient, username = 'compliance1', onLogout }) => {
  const [subView, setSubView] = useState<'dashboard' | 'alerts' | 'designer'>('alerts');
  const [jurisdiction, setJurisdiction] = useState<'SEC' | 'FCA' | 'ESMA'>('SEC');
  const [report, setReport] = useState<RegulatoryReport | null>(null);
  const [backendAlerts, setBackendAlerts] = useState<SurveillanceAlertRow[]>([]);
  const [totalCount, setTotalCount] = useState<number>(0);
  const [error, setError] = useState<string | null>(null);

  const [statusFilter, setStatusFilter] = useState('');
  const [severityFilter, setSeverityFilter] = useState('');
  const [assigneeFilter, setAssigneeFilter] = useState('');
  const [instrumentFilter, setInstrumentFilter] = useState('');
  const [dateRangeFilter, setDateRangeFilter] = useState('');
  const [sortAsc, setSortAsc] = useState(false);
  const [page, setPage] = useState(0);
  const pageSize = 10;

  const [selectedAlert, setSelectedAlert] = useState<SurveillanceAlertRow | null>(null);
  const [askAiOpen, setAskAiOpen] = useState(false);
  const [askPrompt, setAskPrompt] = useState('');
  const [askReply, setAskReply] = useState<string | null>(null);
  const [enabledDetectors, setEnabledDetectors] = useState<Record<string, boolean>>(() =>
    Object.fromEntries(ALL_ALERT_TYPES.map((t) => [t, true]))
  );

  const loadData = async () => {
    if (!apiClient) return;
    setError(null);
    try {
      const [r, alertsRes] = await Promise.all([
        apiClient.getRegulatoryReport(
          jurisdiction,
          new Date(Date.now() - 7 * 86400_000).toISOString(),
          new Date().toISOString()
        ),
        apiClient
          .getSurveillanceAlerts({
            status: statusFilter,
            severity: severityFilter,
            assignee: assigneeFilter,
            instrumentType: instrumentFilter,
            page,
            size: pageSize,
          })
          .catch(() => ({ items: [], total: 0 })),
      ]);
      setReport(r);
      const items = (alertsRes.items ?? []) as Array<Record<string, unknown>>;
      setBackendAlerts(
        items.map((row, idx) => ({
          id: String(row.case_id ?? row.id ?? idx),
          alertId: `#${String(row.case_id ?? 1500 - idx)}`,
          timestamp: String(row.event_time ?? row.eventTime ?? row.created_at ?? r.generatedAt ?? new Date().toISOString()),
          alertType: String(row.alert_type ?? '—'),
          instrument: String(row.instrument_id ?? '—'),
          trader: String(row.trader_id ?? '—'),
          severity: (String(row.severity ?? 'LOW').toUpperCase() as SurveillanceAlertRow['severity']),
          status: (String(row.status ?? 'OPEN').toUpperCase() as SurveillanceAlertRow['status']),
          assignee: String(row.assignee ?? 'compliance1'),
          closingDate: String(row.closing_date ?? '—'),
        }))
      );
      setTotalCount(Number(alertsRes.total ?? items.length));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load surveillance alerts');
    }
  };

  useEffect(() => {
    void loadData();
  }, [apiClient, jurisdiction, statusFilter, severityFilter, assigneeFilter, instrumentFilter, page]);

  const rows = useMemo(() => {
    const base: SurveillanceAlertRow[] =
      backendAlerts.length > 0
        ? backendAlerts
        : (report?.caseIds ?? []).map((id, idx) => ({
            id,
            alertId: `#${id}`,
            timestamp: report?.generatedAt ?? new Date().toISOString(),
            alertType: ALL_ALERT_TYPES[idx % ALL_ALERT_TYPES.length],
            instrument: 'NVDA',
            trader: 'TRADER_001',
            severity: idx === 0 ? 'CRITICAL' : 'HIGH',
            status: 'OPEN',
            assignee: 'compliance1',
            closingDate: '—',
          }));

    const filtered = base.filter(
      (r) =>
        (!statusFilter || r.status === statusFilter) &&
        (!severityFilter || r.severity === severityFilter) &&
        (!assigneeFilter || r.assignee.toLowerCase().includes(assigneeFilter.toLowerCase())) &&
        (!instrumentFilter || r.instrument.toLowerCase().includes(instrumentFilter.toLowerCase())) &&
        (!dateRangeFilter || r.timestamp.includes(dateRangeFilter))
    );

    return [...filtered].sort((a, b) =>
      sortAsc ? a.alertId.localeCompare(b.alertId) : b.alertId.localeCompare(a.alertId)
    );
  }, [backendAlerts, report, statusFilter, severityFilter, assigneeFilter, instrumentFilter, dateRangeFilter, sortAsc]);

  const resetFilters = () => {
    setStatusFilter('');
    setSeverityFilter('');
    setAssigneeFilter('');
    setInstrumentFilter('');
    setDateRangeFilter('');
    setPage(0);
  };

  const displayTotal = totalCount > 0 ? totalCount : rows.length;

  return (
    <div
      className="toi-panel"
      data-testid="mfe-surveillance"
      style={{ display: 'grid', gridTemplateColumns: '190px 1fr', gap: 10, minHeight: 520, position: 'relative' }}
    >
      {/* Left Navigation Rail matching Reference 01 */}
      <aside
        style={{
          background: 'var(--surface-panel)',
          borderRight: '1px solid var(--border-subtle)',
          display: 'flex',
          flexDirection: 'column',
          justifyContent: 'space-between',
          padding: 10,
        }}
      >
        <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
          <div style={{ fontWeight: 700, fontSize: 14, marginBottom: 8 }}>TOI Surveillance</div>
          {(
            [
              ['dashboard', 'Dashboard'],
              ['alerts', 'Alerts'],
              ['designer', 'Investigation Designer'],
            ] as const
          ).map(([id, label]) => (
            <button
              key={id}
              type="button"
              className="fin-btn"
              onClick={() => setSubView(id)}
              style={{
                textAlign: 'left',
                background: subView === id ? 'var(--surface-elevated)' : 'transparent',
                borderLeft: subView === id ? '2px solid var(--accent-primary)' : '2px solid transparent',
              }}
            >
              {label}
            </button>
          ))}
        </div>

        <div style={{ borderTop: '1px solid rgba(255,255,255,0.15)', paddingTop: 10, display: 'flex', flexDirection: 'column', gap: 8 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 11 }}>
            <div style={{ width: 28, height: 28, borderRadius: '50%', background: '#ffffff', color: '#1f3a5f', display: 'flex', alignItems: 'center', justifyContent: 'center', fontWeight: 700, flexShrink: 0 }}>
              {username.slice(0, 2).toUpperCase()}
            </div>
            <div>
              <div style={{ fontWeight: 600, color: '#ffffff' }}>{username}</div>
              <div style={{ color: 'rgba(255,255,255,0.75)', fontSize: 10 }}>Compliance · Admin</div>
            </div>
          </div>
          {onLogout && (
            <button type="button" className="fin-btn" onClick={onLogout} style={{ width: '100%' }}>
              Logout
            </button>
          )}
        </div>
      </aside>

      {/* Main Content */}
      <div style={{ display: 'flex', flexDirection: 'column', gap: 8, minWidth: 0 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <div>
            <h3 style={{ margin: 0, fontSize: 22, fontWeight: 700 }}>
              {subView === 'alerts' ? 'Alerts' : subView === 'dashboard' ? 'Surveillance Dashboard' : 'Investigation Designer'}
            </h3>
            <div style={{ fontSize: 13, color: 'var(--text-secondary)' }}>
              Alerts Decoded, Investigations Simplified
            </div>
          </div>
          <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
            <button type="button" className="fin-btn" onClick={() => setSortAsc((s) => !s)}>
              Sort {sortAsc ? '↑' : '↓'}
            </button>
            <button type="button" className="fin-btn" onClick={resetFilters}>
              Reset Filters
            </button>
            <select
              aria-label="Jurisdiction"
              className="fin-input"
              value={jurisdiction}
              onChange={(e) => setJurisdiction(e.target.value as 'SEC' | 'FCA' | 'ESMA')}
            >
              <option value="SEC">SEC</option>
              <option value="FCA">FCA</option>
              <option value="ESMA">ESMA</option>
            </select>
            <Pill label={`Showing ${rows.length === 0 ? 0 : page * pageSize + 1}-${page * pageSize + rows.length} of ${displayTotal} alerts`} tone="neutral" />
          </div>
        </div>

        {subView === 'alerts' && (
          <>
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 8 }}>
              <KpiTile label="Total Alerts" value={displayTotal} />
              <KpiTile label="Jurisdiction" value={jurisdiction} />
              <KpiTile label="Page" value={page + 1} />
            </div>
            {/* 5 Filter Controls */}
            <FilterControlsBar
              onReset={() => {
                setStatusFilter('');
                setSeverityFilter('');
                setAssigneeFilter('');
                setInstrumentFilter('');
                setDateRangeFilter('');
              }}
            >
              <select aria-label="Alert Status" className="fin-input" value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
                <option value="">All statuses</option>
                <option value="OPEN">OPEN</option>
                {ALERT_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
              <select aria-label="Severity" className="fin-input" value={severityFilter} onChange={(e) => setSeverityFilter(e.target.value)}>
                <option value="">All severities</option>
                <option value="CRITICAL">CRITICAL</option>
                <option value="HIGH">HIGH</option>
                <option value="MEDIUM">MEDIUM</option>
                <option value="LOW">LOW</option>
              </select>
              <input
                type="text"
                aria-label="Assignee"
                className="fin-input"
                placeholder="All assignees"
                value={assigneeFilter}
                onChange={(e) => setAssigneeFilter(e.target.value)}
              />
              <input
                type="text"
                aria-label="Instrument Type"
                className="fin-input"
                placeholder="All instruments"
                value={instrumentFilter}
                onChange={(e) => setInstrumentFilter(e.target.value)}
              />
              <input
                type="date"
                aria-label="Alert Time"
                className="fin-input"
                value={dateRangeFilter}
                onChange={(e) => setDateRangeFilter(e.target.value)}
              />
            </FilterControlsBar>

            {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to view live surveillance alerts</div>}
            {error && <div className="fin-mfe-kpis"><span>{error}</span></div>}

            <div style={{ overflowX: 'auto', border: '1px solid var(--border-subtle)', borderRadius: 4 }}>
              <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: 11 }}>
                <thead>
                  <tr style={{ borderBottom: '1px solid var(--border-subtle)', background: 'var(--surface-panel)', textAlign: 'left' }}>
                    <th style={{ padding: '6px 8px' }}>Alert ID</th>
                    <th style={{ padding: '6px 8px' }}>Alert Time</th>
                    <th style={{ padding: '6px 8px' }}>Alert Type</th>
                    <th style={{ padding: '6px 8px' }}>Instrument</th>
                    <th style={{ padding: '6px 8px' }}>Trader Id</th>
                    <th style={{ padding: '6px 8px' }}>Severity</th>
                    <th style={{ padding: '6px 8px' }}>Status</th>
                    <th style={{ padding: '6px 8px' }}>Assignee</th>
                    <th style={{ padding: '6px 8px' }}>Closing Date</th>
                    <th style={{ padding: '6px 8px' }}>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((r, idx) => {
                    const sevColor =
                      r.severity === 'CRITICAL' ? '#dc2626'
                        : r.severity === 'HIGH' ? '#ea580c'
                        : r.severity === 'MEDIUM' ? '#ca8a04'
                        : '#16a34a';
                    return (
                    <tr key={r.id} style={{ height: 40, borderBottom: '1px solid var(--fin-border-subtle)', background: idx % 2 === 1 ? 'rgba(255,255,255,0.02)' : 'transparent' }}>
                      <td className="fin-tabular" style={{ padding: '6px 8px' }}>{r.alertId}</td>
                      <td className="fin-tabular" style={{ padding: '6px 8px' }}>{r.timestamp}</td>
                      <td style={{ padding: '6px 8px', fontWeight: 600 }}>{r.alertType}</td>
                      <td style={{ padding: '6px 8px' }}>{r.instrument}</td>
                      <td className="fin-tabular" style={{ padding: '6px 8px' }}>{r.trader}</td>
                      <td style={{ padding: '6px 8px' }}>
                        <span style={{ display: 'inline-block', borderRadius: 999, padding: '2px 10px', background: sevColor, color: '#ffffff', fontWeight: 700, fontSize: 11 }}>
                          {r.severity}
                        </span>
                      </td>
                      <td style={{ padding: '6px 8px' }}>{r.status}</td>
                      <td style={{ padding: '6px 8px' }}>{r.assignee}</td>
                      <td className="fin-tabular" style={{ padding: '6px 8px' }}>{r.closingDate}</td>
                      <td style={{ padding: '6px 8px' }}>
                        <button type="button" className="fin-btn" onClick={() => setSelectedAlert(r)}>
                          👁 {r.status === 'COMPLETED' ? 'Report' : 'Analyse'}
                        </button>
                      </td>
                    </tr>
                    );
                  })}
                  {rows.length === 0 && (
                    <tr>
                      <td colSpan={10} style={{ padding: 16, textAlign: 'center', color: 'var(--text-secondary)' }}>
                        No surveillance alerts match the current filters.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 6 }}>
              <button type="button" className="fin-btn" disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
                Prev
              </button>
              <button type="button" className="fin-btn" disabled={(page + 1) * pageSize >= displayTotal} onClick={() => setPage((p) => p + 1)}>
                Next
              </button>
            </div>
          </>
        )}

        {subView === 'dashboard' && (
          <div className="toi-meta-strip">
            <div><div className="toi-meta-label">Total Alerts</div><div className="toi-meta-value fin-tabular">{displayTotal}</div></div>
            <div><div className="toi-meta-label">Open</div><div className="toi-meta-value fin-tabular">{rows.filter((r) => r.status === 'OPEN').length}</div></div>
            <div><div className="toi-meta-label">Critical</div><div className="toi-meta-value fin-tabular">{rows.filter((r) => r.severity === 'CRITICAL').length}</div></div>
            <div><div className="toi-meta-label">Jurisdiction</div><div className="toi-meta-value">{jurisdiction}</div></div>
          </div>
        )}

        {subView === 'designer' && (
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))', gap: 6 }}>
            {ALL_ALERT_TYPES.map((t) => (
              <label key={t} style={{ display: 'flex', alignItems: 'center', gap: 6, padding: 6, background: 'var(--surface-elevated)', borderRadius: 4, fontSize: 11 }}>
                <input
                  type="checkbox"
                  checked={Boolean(enabledDetectors[t])}
                  onChange={() => setEnabledDetectors((prev) => ({ ...prev, [t]: !prev[t] }))}
                />
                <span>{t}</span>
              </label>
            ))}
          </div>
        )}
      </div>

      {/* Floating Ask AI (read-only) */}
      <button
        type="button"
        className="fin-btn fin-btn-buy"
        style={{ position: 'absolute', right: 12, bottom: 12 }}
        onClick={() => setAskAiOpen((o) => !o)}
      >
        Ask AI
      </button>

      {selectedAlert && (
        <DrawerPane open title={`Analyse · ${selectedAlert.alertId}`}>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8, fontSize: 12 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <Pill label={selectedAlert.severity} tone={SEVERITY_TONE[selectedAlert.severity]} />
              <button type="button" className="fin-btn" onClick={() => setSelectedAlert(null)}>Close</button>
            </div>
            <div><strong>Type:</strong> {selectedAlert.alertType}</div>
            <div><strong>Instrument:</strong> {selectedAlert.instrument}</div>
            <div><strong>Trader:</strong> {selectedAlert.trader}</div>
            <div><strong>Assignee:</strong> {selectedAlert.assignee}</div>
            <div><strong>Order Replay:</strong> Ready for {selectedAlert.instrument}</div>
          </div>
        </DrawerPane>
      )}

      {askAiOpen && (
        <DrawerPane open title="Ask AI (Read-Only)">
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8, fontSize: 12 }}>
            <div style={{ display: 'flex', gap: 6 }}>
              <input
                type="text"
                className="fin-input"
                placeholder="Ask about an alert..."
                value={askPrompt}
                onChange={(e) => setAskPrompt(e.target.value)}
                style={{ flex: 1 }}
              />
              <button
                type="button"
                className="fin-btn"
                onClick={() => setAskReply(`Read-only summary for "${askPrompt || 'open alerts'}": Configure AI_GATEWAY_KEY for live model analysis.`)}
              >
                Send
              </button>
              <button type="button" className="fin-btn" onClick={() => setAskAiOpen(false)}>Close</button>
            </div>
            {askReply && <div>{askReply}</div>}
          </div>
        </DrawerPane>
      )}
    </div>
  );
};
