export interface AuditVerification {
  valid: boolean;
  totalEvents: number;
  failedSeqNo: number | null;
  message: string;
}

export interface PositionView {
  accountId: string;
  instrumentId: string;
  currency: string;
  netQuantity: number;
  grossBuyQuantity: number;
  grossSellQuantity: number;
  netCashImpact: number;
  tradeCount: number;
}

export interface ReconException {
  exceptionId: string;
  breakType: string;
  internalTradeId: string | null;
  externalConfirmationId: string | null;
  owner: string;
  failProbability: number;
  failReasons: string;
  estimatedPenalty: number;
  financingCost: number;
  currency: string;
  suggestedFix: string;
  status: string;
}

export interface DataConflict {
  conflictId: string;
  entityType: string;
  entityId: string;
  fieldName: string;
  chosenSource: string | null;
  chosenValue: string | null;
  status: string;
}

export interface KillSwitchStatus {
  killSwitchActive: boolean;
  marketDataHealthy: boolean;
  riskChecksHealthy: boolean;
  ordersAllowed: boolean;
}

export interface StressResult {
  scenarioName: string;
  marketLoss: number;
  liquidityHaircut: number;
  counterpartyLoss: number;
  totalStressLoss: number;
}

export interface RegulatoryReport {
  reportId: string;
  jurisdiction: string;
  reportableCaseCount: number;
  caseIds: string[];
  generatedAt: string;
}

export interface ExecutionOrder {
  orderId: string;
  clientOrderId: string;
  accountId: string;
  instrumentId: string;
  side: 'BUY' | 'SELL';
  quantity: number;
  limitPrice: number;
  state: string;
  rejectReason: string | null;
}

export function buildCsv(headers: string[], rows: Array<Array<string | number | null | undefined>>): string {
  const escape = (v: string | number | null | undefined) => {
    const s = v == null ? '' : String(v);
    return s.includes(',') || s.includes('"') || s.includes('\n') ? `"${s.replaceAll('"', '""')}"` : s;
  };
  return [headers.map(escape).join(','), ...rows.map((r) => r.map(escape).join(','))].join('\n');
}

export class FinOpsApiClient {
  private readonly authHeader: string;

  constructor(username: string, password: string) {
    this.authHeader = 'Basic ' + btoa(`${username}:${password}`);
  }

  private async request<T>(path: string, init?: RequestInit): Promise<T> {
    const res = await fetch(path, {
      ...init,
      headers: {
        'Content-Type': 'application/json',
        Authorization: this.authHeader,
        ...(init?.headers ?? {})
      }
    });
    if (!res.ok) {
      throw new Error(`HTTP ${res.status}: ${await res.text()}`);
    }
    return res.json() as Promise<T>;
  }

  verifyAuditChain(): Promise<AuditVerification> {
    return this.request('/api/v1/audit/verify');
  }

  replayPositions(asOfEventTime: string, asOfRecordedTime: string, accountId?: string): Promise<PositionView[]> {
    const q = new URLSearchParams({ asOfEventTime, asOfRecordedTime });
    if (accountId) q.set('accountId', accountId);
    return this.request(`/api/v1/positions/replay?${q.toString()}`);
  }

  recordTrade(payload: Record<string, unknown>): Promise<unknown> {
    return this.request('/api/v1/trades', { method: 'POST', body: JSON.stringify(payload) });
  }

  getOpenExceptions(): Promise<ReconException[]> {
    return this.request('/api/v1/reconciliation/exceptions/open');
  }

  runReconciliation(): Promise<Record<string, number>> {
    return this.request('/api/v1/reconciliation/run', { method: 'POST' });
  }

  decideException(exceptionId: string, approve: boolean, note: string): Promise<ReconException> {
    return this.request(`/api/v1/reconciliation/exceptions/${exceptionId}/decide`, {
      method: 'POST',
      body: JSON.stringify({ approve, note })
    });
  }

  getOpenConflicts(): Promise<DataConflict[]> {
    return this.request('/api/v1/data-quality/conflicts/open');
  }

  resolveConflict(conflictId: string, chosenSource: string, chosenValue: string, note: string): Promise<DataConflict> {
    return this.request(`/api/v1/data-quality/conflicts/${conflictId}/resolve`, {
      method: 'POST',
      body: JSON.stringify({ chosenSource, chosenValue, note })
    });
  }

  runStress(grossExposure: number, netExposure: number): Promise<StressResult[]> {
    return this.request('/api/v1/risk/stress', {
      method: 'POST',
      body: JSON.stringify({ grossExposure, netExposure })
    });
  }

  getRegulatoryReport(jurisdiction: string, from: string, to: string): Promise<RegulatoryReport> {
    const q = new URLSearchParams({ jurisdiction, from, to });
    return this.request(`/api/v1/surveillance/reports?${q.toString()}`);
  }

  submitOrder(payload: Record<string, unknown>): Promise<ExecutionOrder> {
    return this.request('/api/v1/execution/orders', { method: 'POST', body: JSON.stringify(payload) });
  }

  getKillSwitchStatus(): Promise<KillSwitchStatus> {
    return this.request('/api/v1/execution/kill-switch/status');
  }

  activateKillSwitch(reason: string): Promise<{ killSwitchActive: boolean; cancelledOrders: number }> {
    return this.request('/api/v1/execution/kill-switch/activate', {
      method: 'POST',
      body: JSON.stringify({ reason })
    });
  }

  submitApproval(requestType: string, entityId: string, payload: string): Promise<unknown> {
    return this.request('/api/v1/approvals', {
      method: 'POST',
      body: JSON.stringify({ requestType, entityId, payload })
    });
  }
}
