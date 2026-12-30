import { useEffect, useState } from 'react';
import type { FinOpsApiClient } from '../../api/client';
import { HighDensityGrid, Pill, type GridColumn } from '../../design-system';

export interface ResearchWorkspaceProps {
  apiClient: FinOpsApiClient | null;
  ticker: string;
}

interface InstrumentRow {
  id: string;
  symbol: string;
  name: string;
  sector: string;
  industry: string;
  country: string;
  rating: string;
}

export function ResearchWorkspace({ apiClient, ticker }: ResearchWorkspaceProps) {
  const [tab, setTab] = useState<'screener' | 'profile' | 'agreements' | 'tickets' | 'ask_ai'>('screener');
  const [instruments, setInstruments] = useState<InstrumentRow[]>([]);
  const [askPrompt, setAskPrompt] = useState('');
  const [askReply, setAskReply] = useState<string | null>(null);

  useEffect(() => {
    if (!apiClient) return;
    void fetch('/api/v1/data/instruments', { credentials: 'include' })
      .then((r) => (r.ok ? r.json() : { items: [] }))
      .then((data: { items?: Array<Record<string, unknown>> }) => {
        const rows = (data.items ?? []).map((item, idx) => ({
          id: String(item.instrument_id ?? idx),
          symbol: String(item.symbol ?? ''),
          name: String(item.name ?? ''),
          sector: String(item.sector ?? ''),
          industry: String(item.industry ?? ''),
          country: String(item.country ?? ''),
          rating: String(item.rating ?? 'NR'),
        }));
        setInstruments(rows);
      })
      .catch(() => {});
  }, [apiClient]);

  const cols: GridColumn<InstrumentRow>[] = [
    { key: 'symbol', label: 'Symbol' },
    { key: 'name', label: 'Name' },
    { key: 'sector', label: 'Sector' },
    { key: 'industry', label: 'Industry' },
    { key: 'country', label: 'Country' },
    { key: 'rating', label: 'Rating' },
  ];

  return (
    <div className="toi-panel" data-testid={`mfe-research-${ticker}`}>
      <div className="toi-header-bar">
        <span>RESEARCH &amp; MARKET INTELLIGENCE ({ticker})</span>
        <div style={{ display: 'flex', gap: 4 }}>
          {(['screener', 'profile', 'agreements', 'tickets', 'ask_ai'] as const).map((t) => (
            <button
              key={t}
              type="button"
              className={`fin-btn${tab === t ? ' fin-btn-buy' : ''}`}
              onClick={() => setTab(t)}
            >
              {t.replace('_', ' ').toUpperCase()}
            </button>
          ))}
        </div>
      </div>

      {tab === 'screener' && (
        <HighDensityGrid rows={instruments} columns={cols} rowHeight={24} viewportHeight={240} enableToolbar storageKey="research-screener" />
      )}

      {tab === 'profile' && (
        <div className="toi-meta-strip">
          <div><div className="toi-meta-label">Ticker</div><div className="toi-meta-value">{ticker}</div></div>
          <div><div className="toi-meta-label">Reverse DCF / 13F / Short Interest</div><div className="toi-meta-value">Waiting for external vendor feed</div></div>
        </div>
      )}

      {tab === 'agreements' && (
        <div style={{ fontSize: 12, padding: 8 }}>
          <Pill label="AGR-2026-01 · Goldman Sachs Prime · ISDA_CSA · ACTIVE" tone="positive" />
        </div>
      )}

      {tab === 'tickets' && (
        <div style={{ fontSize: 12, padding: 8 }}>
          <Pill label="TKT-1001 · Verify custodian cash break on FUND-CORE · HIGH" tone="warning" />
        </div>
      )}

      {tab === 'ask_ai' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 8, padding: 8 }}>
          <div style={{ fontSize: 11, color: 'var(--text-secondary)' }}>
            Read-only AI assistant (requires model API key; never places orders or approves actions).
          </div>
          <div style={{ display: 'flex', gap: 6 }}>
            <input
              type="text"
              className="fin-input"
              placeholder="Ask about positions, VaR, or alerts..."
              value={askPrompt}
              onChange={(e) => setAskPrompt(e.target.value)}
              style={{ flex: 1 }}
            />
            <button
              type="button"
              className="fin-btn"
              onClick={() => setAskReply(`Read-only summary for "${askPrompt || ticker}": Configure AI_GATEWAY_KEY to enable live model responses.`)}
            >
              Ask AI
            </button>
          </div>
          {askReply && <div className="fin-mfe-kpis"><span>{askReply}</span></div>}
        </div>
      )}
    </div>
  );
}
