export interface OrderRequest {
  symbol: string;
  side: 'BUY' | 'SELL';
  qty: number;
  limitPrice: number;
  referencePrice: number;
  mfaVerified: boolean;
  killSwitchActive: boolean;
}

export interface PreTradeCheckResult {
  allowed: boolean;
  reasons: string[];
  notional: number;
}

const MAX_ORDER_NOTIONAL = 5_000_000;
const MAX_COLLAR_PCT = 0.05;

export function evaluatePreTradeGuardrails(order: OrderRequest): PreTradeCheckResult {
  const reasons: string[] = [];
  const notional = order.qty * order.limitPrice;

  if (order.killSwitchActive) {
    reasons.push('Kill-switch is ARMED; all new order routing is blocked.');
  }
  if (!order.mfaVerified) {
    reasons.push('Step-Up TOTP MFA verification is required before routing.');
  }
  if (order.qty <= 0 || !Number.isFinite(order.qty)) {
    reasons.push('Order quantity must be positive.');
  }
  if (notional > MAX_ORDER_NOTIONAL) {
    reasons.push(`Order notional ($${notional.toLocaleString()}) exceeds $5,000,000 limit.`);
  }
  if (order.referencePrice > 0) {
    const dev = Math.abs(order.limitPrice - order.referencePrice) / order.referencePrice;
    if (dev > MAX_COLLAR_PCT) {
      reasons.push(`Limit price deviates ${(dev * 100).toFixed(2)}% from reference (max 5.00%).`);
    }
  }

  return {
    allowed: reasons.length === 0,
    reasons,
    notional,
  };
}
