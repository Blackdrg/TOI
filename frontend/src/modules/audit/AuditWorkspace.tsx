import { useEffect, useState } from 'react';
import type { FinOpsApiClient } from '../../api/client';
import { KillSwitchBadge } from '../../design-system';

export interface AuditWorkspaceProps {
  apiClient: FinOpsApiClient | null;
  ticker: string;
  killSwitchActive: boolean;
}

export function AuditWorkspace({ apiClient, ticker, killSwitchActive }: AuditWorkspaceProps) {
  const [auditStatus, setAuditStatus] = useState<string>('');
  const [checkedCount, setCheckedCount] = useState<number | null>(null);

  const verify = async () => {
    if (!apiClient) return;
    try {
      const res = await apiClient.verifyAuditChain();
      setAuditStatus(res.valid ? 'VALID' : 'INVALID');
      setCheckedCount(res.totalEvents);
    } catch (err) {
      setAuditStatus(err instanceof Error ? err.message : 'Verification failed');
    }
  };

  useEffect(() => {
    void verify();
  }, [apiClient]);

  return (
    <div className="fin-mfe-body" data-testid={`mfe-audit-${ticker}`}>
      <div className="fin-order-row">
        <h4>Immutable Audit Chain &amp; Controls</h4>
        <KillSwitchBadge active={killSwitchActive} />
        <button type="button" className="fin-btn" disabled={!apiClient} onClick={() => void verify()}>
          Verify Hash Chain
        </button>
      </div>
      {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to verify audit chain</div>}
      <div className="fin-mfe-kpis">
        <span>Chain Status: <strong>{auditStatus || 'PENDING'}</strong></span>
        {checkedCount !== null && <span>Verified Events: <strong className="fin-tabular">{checkedCount}</strong></span>}
      </div>
    </div>
  );
}
