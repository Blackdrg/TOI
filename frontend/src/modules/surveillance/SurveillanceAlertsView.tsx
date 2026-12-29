import React, { useEffect, useState } from 'react';
import { FinOpsApiClient, type RegulatoryReport } from '../../api/client';
import { HighDensityGrid, type GridColumn } from '../../design-system';
import '../modules.css';

interface Props {
  apiClient: FinOpsApiClient | null;
}

export const SurveillanceAlertsView: React.FC<Props> = ({ apiClient }) => {
  const [jurisdiction, setJurisdiction] = useState<'SEC' | 'FCA' | 'ESMA'>('SEC');
  const [report, setReport] = useState<RegulatoryReport | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadReport = async (jur: 'SEC' | 'FCA' | 'ESMA') => {
    if (!apiClient) return;
    setError(null);
    try {
      const r = await apiClient.getRegulatoryReport(
        jur,
        new Date(Date.now() - 7 * 86400_000).toISOString(),
        new Date().toISOString()
      );
      setReport(r);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load surveillance report');
    }
  };

  useEffect(() => {
    void loadReport(jurisdiction);
  }, [apiClient, jurisdiction]);

  const rows = (report?.caseIds ?? []).map((id) => ({
    id,
    caseId: id,
    jurisdiction: report?.jurisdiction ?? jurisdiction,
    reportId: report?.reportId ?? '—',
    generatedAt: report?.generatedAt ?? '—',
    status: 'REPORTABLE',
  }));

  const cols: GridColumn<(typeof rows)[0]>[] = [
    { key: 'caseId', label: 'CASE ID' },
    { key: 'jurisdiction', label: 'JURISDICTION' },
    { key: 'reportId', label: 'REPORT ID' },
    { key: 'generatedAt', label: 'GENERATED AT' },
    { key: 'status', label: 'STATUS' },
  ];

  return (
    <div className="toi-panel" data-testid="mfe-surveillance">
      <div className="toi-header-bar">
        <span>SURVEILLANCE &amp; REGULATORY ALERTS</span>
        <div style={{ display: 'flex', gap: 6 }}>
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
          <button type="button" className="fin-btn" disabled={!apiClient} onClick={() => loadReport(jurisdiction)}>
            Refresh
          </button>
        </div>
      </div>

      {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to view surveillance cases</div>}
      {error && <div className="fin-mfe-kpis"><span>Error: {error}</span></div>}

      <div className="toi-meta-strip">
        <div>
          <div className="toi-meta-label">Jurisdiction</div>
          <div className="toi-meta-value">{report?.jurisdiction ?? jurisdiction}</div>
        </div>
        <div>
          <div className="toi-meta-label">Reportable Cases</div>
          <div className="toi-meta-value">{report?.reportableCaseCount ?? 0}</div>
        </div>
        <div>
          <div className="toi-meta-label">Report ID</div>
          <div className="toi-meta-value">{report?.reportId ?? '—'}</div>
        </div>
        <div>
          <div className="toi-meta-label">Window</div>
          <div className="toi-meta-value">Last 7 Days</div>
        </div>
      </div>

      <HighDensityGrid rows={rows} columns={cols} rowHeight={26} viewportHeight={170} />
    </div>
  );
};
