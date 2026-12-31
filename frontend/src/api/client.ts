export interface AuthMe {
  username: string;
  roles: string[];
  tenantId: string;
  mfaEnrolled: boolean;
  passwordChangeRequired?: boolean;
}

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

export interface VarSimulationRun {
  runId: string;
  accountId: string;
  method: string;
  varAmount: number;
  expectedShortfall: number;
  currency: string;
  limitBreached: boolean;
  breachMessage: string | null;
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

  constructor(tokenOrUsername: string, password?: string) {
    if (password !== undefined && password !== '') {
      this.authHeader = 'Basic ' + btoa(`${tokenOrUsername}:${password}`);
    } else {
      this.authHeader = `Bearer ${tokenOrUsername}`;
    }
  }

  static async login(
    username: string,
    password: string
  ): Promise<{ client: FinOpsApiClient; auth: AuthMe & { token: string; expiresInSeconds: number } }> {
    const baseUrl = (import.meta as { env?: Record<string, string> }).env?.VITE_API_BASE_URL ?? '';
    const res = await fetch(`${baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username, password }),
    });
    if (!res.ok) {
      throw new Error(`HTTP ${res.status}: ${await res.text()}`);
    }
    const data = (await res.json()) as AuthMe & { token: string; expiresInSeconds: number };
    return {
      client: new FinOpsApiClient(data.token),
      auth: data,
    };
  }

  private async request<T>(path: string, init?: RequestInit): Promise<T> {
    const baseUrl = (import.meta as { env?: Record<string, string> }).env?.VITE_API_BASE_URL ?? '';
    const res = await fetch(`${baseUrl}${path}`, {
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
    const json = (await res.json()) as unknown;
    if (
      json !== null &&
      typeof json === 'object' &&
      'success' in json &&
      'data' in json &&
      'meta' in json
    ) {
      return (json as { data: T }).data;
    }
    return json as T;
  }

  verifyAuditChain(): Promise<AuditVerification> {
    return this.request('/api/v1/audit/verify');
  }

  getAuthMe(): Promise<AuthMe> {
    return this.request('/api/v1/auth/me');
  }

  changePassword(currentPassword: string, newPassword: string): Promise<{ status: string; passwordChangeRequired: boolean; mfaSecret?: string }> {
    return this.request('/api/v1/auth/change-password', {
      method: 'POST',
      body: JSON.stringify({ currentPassword, newPassword }),
    });
  }

  confirmMfa(code: number): Promise<{ status: string; mfaSecretConfirmed: boolean }> {
    return this.request('/api/v1/auth/mfa/confirm', {
      method: 'POST',
      body: JSON.stringify({ code }),
    });
  }

  replayPositions(asOfEventTime: string, asOfRecordedTime: string, accountId?: string): Promise<PositionView[]> {
    const q = new URLSearchParams({ asOfEventTime, asOfRecordedTime });
    if (accountId) q.set('accountId', accountId);
    return this.request(`/api/v1/positions/replay?${q.toString()}`);
  }

  recordTrade(payload: Record<string, unknown>): Promise<unknown> {
    return this.request('/api/v1/trades', { method: 'POST', body: JSON.stringify(payload) });
  }

  cancelTrade(tradeId: string, reason: string): Promise<unknown> {
    return this.request(`/api/v1/trades/${tradeId}/cancel`, { method: 'POST', body: JSON.stringify({ reason }) });
  }

  getFifoPnl(accountId: string, instrumentId: string, markPrice: number): Promise<Record<string, number>> {
    const q = new URLSearchParams({ accountId, instrumentId, markPrice: String(markPrice) });
    return this.request(`/api/v1/trades/pnl?${q.toString()}`);
  }

  ingestPriceCsv(sourceName: string, fileName: string, content: string): Promise<Record<string, unknown>> {
    return this.request('/api/v1/data-quality/ingest', {
      method: 'POST',
      body: JSON.stringify({ sourceName, format: 'CSV', fileName, content })
    });
  }

  getOpenExceptions(): Promise<ReconException[]> {
    return this.request('/api/v1/reconciliation/exceptions/open');
  }

  runReconciliation(): Promise<Record<string, number>> {
    return this.request('/api/v1/reconciliation/run', { method: 'POST' });
  }

  decideException(exceptionId: string, approve: boolean, note: string, mfaCode?: number): Promise<ReconException> {
    return this.request(`/api/v1/reconciliation/exceptions/${exceptionId}/decide`, {
      method: 'POST',
      headers: mfaCode != null ? { 'X-MFA-Code': String(mfaCode) } : undefined,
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

  runVar(payload: {
    accountId: string;
    method: 'HISTORICAL' | 'PARAMETRIC' | 'MONTE_CARLO';
    portfolioValue: number;
    historicalReturns: number[];
    confidenceLevel: number;
    horizonDays: number;
    currency: string;
  }): Promise<VarSimulationRun> {
    return this.request('/api/v1/risk/var', {
      method: 'POST',
      body: JSON.stringify(payload)
    });
  }

  priceOption(payload: {
    optionType: 'CALL' | 'PUT';
    spot: number;
    strike: number;
    timeYears: number;
    riskFreeRate: number;
    volatility: number;
  }): Promise<{ price: number; delta: number; gamma: number; vega: number; theta: number; rho: number }> {
    return this.request('/api/v1/risk/options/price', { method: 'POST', body: JSON.stringify(payload) });
  }

  almgrenChriss(payload: { totalQty: number; horizonT: number; kappa: number; numSlices: number }): Promise<number[]> {
    return this.request('/api/v1/execution/schedule/almgren-chriss', {
      method: 'POST',
      body: JSON.stringify(payload)
    });
  }

  getRegulatoryReport(jurisdiction: string, from: string, to: string): Promise<RegulatoryReport> {
    const q = new URLSearchParams({ jurisdiction, from, to });
    return this.request(`/api/v1/surveillance/reports?${q.toString()}`);
  }

  submitOrder(payload: Record<string, unknown>, mfaCode?: string | number): Promise<ExecutionOrder> {
    const code = mfaCode ?? payload.mfaCode;
    return this.request('/api/v1/execution/orders', {
      method: 'POST',
      headers: code != null && String(code).trim() !== '' ? { 'X-MFA-Code': String(code) } : undefined,
      body: JSON.stringify(payload),
    });
  }

  getKillSwitchStatus(): Promise<KillSwitchStatus> {
    return this.request('/api/v1/execution/kill-switch/status');
  }

  getOrders(): Promise<ExecutionOrder[]> {
    return this.request<ExecutionOrder[]>('/api/v1/execution/orders');
  }

  getPositions(accountId?: string): Promise<PositionView[]> {
    const qs = accountId ? `?accountId=${encodeURIComponent(accountId)}` : '';
    return this.request<PositionView[]>(`/api/v1/ledger/positions${qs}`);
  }

  activateKillSwitch(reason: string, mfaCode?: string | number): Promise<{ killSwitchActive: boolean; cancelledOrders: number }> {
    return this.request('/api/v1/execution/kill-switch/activate', {
      method: 'POST',
      headers: mfaCode != null && String(mfaCode).trim() !== '' ? { 'X-MFA-Code': String(mfaCode) } : undefined,
      body: JSON.stringify({ reason })
    });
  }

  getInstruments(): Promise<{ items?: Array<Record<string, unknown>> }> {
    return this.request('/api/v1/data/instruments');
  }

  getFunds(): Promise<Array<{
    fund_id: string;
    name: string;
    nav: number;
    total_assets: number;
    total_liabilities: number;
    shares_outstanding: number;
    benchmark: string;
    currency: string;
  }>> {
    return this.request('/api/v1/data/funds');
  }

  getSurveillanceAlerts(params: {
    status: string;
    severity: string;
    assignee: string;
    instrumentType: string;
    page: number;
    size: number;
  }): Promise<{ items?: Array<Record<string, unknown>>; total?: number }> {
    const q = new URLSearchParams({
      status: params.status,
      severity: params.severity,
      assignee: params.assignee,
      instrumentType: params.instrumentType,
      page: String(params.page),
      size: String(params.size),
    });
    return this.request(`/api/v1/surveillance/alerts?${q.toString()}`);
  }

  cancelOrder(orderId: string, reason: string): Promise<ExecutionOrder> {
    return this.request(`/api/v1/execution/orders/${orderId}/cancel`, {
      method: 'POST',
      body: JSON.stringify({ reason })
    });
  }

  getPendingApprovals(): Promise<Array<{ requestId: string; requestType: string; entityId: string; maker: string; status: string }>> {
    return this.request('/api/v1/approvals/pending');
  }

  decideApproval(requestId: string, approve: boolean, reason: string, mfaCode?: number): Promise<unknown> {
    return this.request(`/api/v1/approvals/${requestId}/decide`, {
      method: 'POST',
      headers: mfaCode != null ? { 'X-MFA-Code': String(mfaCode) } : undefined,
      body: JSON.stringify({ approve, reason })
    });
  }

  submitApproval(requestType: string, entityId: string, payload: string): Promise<unknown> {
    return this.request('/api/v1/approvals', {
      method: 'POST',
      body: JSON.stringify({ requestType, entityId, payload })
    });
  }

  runWhatIf(payload: {
    symbol: string;
    marketValue: number;
    beta: number;
    baseVar99: number;
    equityShockPct: number;
    volShockPct: number;
    maxVar99Limit: number;
  }): Promise<{ symbol: string; stressedPnl: number; stressedVar99: number; breached: boolean }> {
    return this.request('/api/v1/risk/what-if', {
      method: 'POST',
      body: JSON.stringify(payload)
    });
  }

  requestRfq(symbol: string, quantity: number, side: 'BUY' | 'SELL', referencePrice: number): Promise<{
    rfqId: string;
    symbol: string;
    quantity: number;
    side: string;
    dealerQuote: number;
    status: string;
  }> {
    return this.request('/api/v1/execution/rfq', {
      method: 'POST',
      body: JSON.stringify({ symbol, quantity, side, referencePrice })
    });
  }

  sendChat(room: string, body: string): Promise<{ messageId: string; sender: string; room: string; ciphertext: string; sentAt: string }> {
    return this.request('/api/v1/chat/send', {
      method: 'POST',
      body: JSON.stringify({ room, body })
    });
  }

  getNews(symbol?: string): Promise<Array<{ id: string; symbol: string; source: string; headline: string; publishedAt: string }>> {
    const q = symbol ? `?symbol=${encodeURIComponent(symbol)}` : '';
    return this.request(`/api/v1/news${q}`);
  }
}
