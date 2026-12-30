import { useEffect, useState } from 'react';
import type { FinOpsApiClient } from '../../api/client';

export interface ApprovalsWorkspaceProps {
  apiClient: FinOpsApiClient | null;
}

export function ApprovalsWorkspace({ apiClient }: ApprovalsWorkspaceProps) {
  const [approvals, setApprovals] = useState<Array<{ requestId: string; requestType: string; entityId: string; maker: string; status: string }>>([]);
  const [statusMsg, setStatusMsg] = useState('');
  const [mfaCode, setMfaCode] = useState('');

  const loadApprovals = async () => {
    if (!apiClient) return;
    try {
      const list = await apiClient.getPendingApprovals();
      setApprovals(Array.isArray(list) ? list : []);
      setStatusMsg(`Loaded ${Array.isArray(list) ? list.length : 0} pending approvals`);
    } catch (err) {
      setStatusMsg(err instanceof Error ? err.message : 'Failed to load approvals');
    }
  };

  useEffect(() => {
    void loadApprovals();
  }, [apiClient]);

  return (
    <div className="fin-mfe-body" data-testid="mfe-approvals">
      <div className="fin-order-row">
        <h4>Maker-Checker Approvals Queue</h4>
        <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
          <input
            type="text"
            className="fin-input"
            aria-label="Approvals MFA Code"
            placeholder="MFA Code"
            value={mfaCode}
            onChange={(e) => setMfaCode(e.target.value)}
            style={{ width: 96 }}
          />
          <button type="button" className="fin-btn" disabled={!apiClient} onClick={() => void loadApprovals()}>
            Refresh Queue
          </button>
        </div>
      </div>
      {statusMsg && <div className="fin-mfe-kpis"><span>{statusMsg}</span></div>}
      {!apiClient && <div className="fin-sim-banner">DISCONNECTED · Sign in to review pending approvals</div>}
      {approvals.length > 0 ? (
        <div className="fin-mfe-kpis" style={{ flexDirection: 'column', alignItems: 'stretch', gap: 6 }}>
          {approvals.map((a) => (
            <div key={a.requestId} className="fin-order-row" style={{ justifyContent: 'space-between' }}>
              <span className="fin-tabular">{a.requestId} · {a.requestType} · {a.entityId} · {a.maker} · {a.status}</span>
              <div style={{ display: 'flex', gap: 6 }}>
                <button
                  type="button"
                  className="fin-btn fin-btn-buy"
                  disabled={!apiClient}
                  onClick={async () => {
                    if (!apiClient) return;
                    try {
                      await apiClient.decideApproval(a.requestId, true, 'Approved in terminal', mfaCode ? Number(mfaCode) : undefined);
                      setApprovals((prev) => prev.filter((x) => x.requestId !== a.requestId));
                      setStatusMsg(`Approved ${a.requestId}`);
                    } catch (err) {
                      setStatusMsg(err instanceof Error ? err.message : 'Approval failed');
                    }
                  }}
                >
                  Approve
                </button>
                <button
                  type="button"
                  className="fin-btn fin-btn-sell"
                  disabled={!apiClient}
                  onClick={async () => {
                    if (!apiClient) return;
                    try {
                      await apiClient.decideApproval(a.requestId, false, 'Rejected in terminal', mfaCode ? Number(mfaCode) : undefined);
                      setApprovals((prev) => prev.filter((x) => x.requestId !== a.requestId));
                      setStatusMsg(`Rejected ${a.requestId}`);
                    } catch (err) {
                      setStatusMsg(err instanceof Error ? err.message : 'Rejection failed');
                    }
                  }}
                >
                  Reject
                </button>
              </div>
            </div>
          ))}
        </div>
      ) : (
        <div className="fin-mfe-kpis"><span>No pending approvals.</span></div>
      )}
    </div>
  );
}
