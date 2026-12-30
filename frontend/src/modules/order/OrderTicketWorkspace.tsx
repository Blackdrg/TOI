import { useState } from 'react';
import type { FinOpsApiClient } from '../../api/client';
import { MfaCodeInput } from '../../design-system';
import { evaluatePreTradeGuardrails } from '../../domain/preTradeGuardrails';

export interface OrderTicketWorkspaceProps {
  apiClient: FinOpsApiClient | null;
  ticker: string;
  livePrice: number;
  mfaVerified: boolean;
  onVerifyMfa: (code: string) => void | Promise<void>;
}

export function OrderTicketWorkspace({
  apiClient,
  ticker,
  livePrice,
  mfaVerified,
  onVerifyMfa,
}: OrderTicketWorkspaceProps) {
  const [accountId, setAccountId] = useState('ACC-1');
  const [side, setSide] = useState<'BUY' | 'SELL'>('BUY');
  const [qty, setQty] = useState('1000');
  const [limitPrice, setLimitPrice] = useState(livePrice > 0 ? livePrice.toFixed(2) : '100');
  const [strategy, setStrategy] = useState('LIMIT');
  const [targetVenue, setTargetVenue] = useState('XNAS');
  const [mfaCode, setMfaCode] = useState('');
  const [orderStatus, setOrderStatus] = useState('');

  const numericPrice = Number(limitPrice) || livePrice || 100;
  const guardrail = evaluatePreTradeGuardrails({
    symbol: ticker,
    side,
    qty: Number(qty) || 0,
    limitPrice: numericPrice,
    referencePrice: livePrice || numericPrice,
    mfaVerified,
    killSwitchActive: false,
  });

  return (
    <div className="fin-mfe-body" data-testid={`mfe-order-${ticker}`}>
      <div className="fin-order-ticket">
        <div className="fin-order-row">
          <strong>{ticker}</strong>
          <button type="button" className={`fin-btn ${side === 'BUY' ? 'fin-btn-buy' : ''}`} onClick={() => setSide('BUY')}>
            BUY
          </button>
          <button type="button" className={`fin-btn ${side === 'SELL' ? 'fin-btn-sell' : ''}`} onClick={() => setSide('SELL')}>
            SELL
          </button>
          <input aria-label="Order Account" className="fin-input" value={accountId} onChange={(e) => setAccountId(e.target.value)} placeholder="Account" />
          <input aria-label="Order Quantity" className="fin-input fin-tabular" value={qty} onChange={(e) => setQty(e.target.value)} placeholder="Qty" />
          <input aria-label="Limit Price" className="fin-input fin-tabular" value={limitPrice} onChange={(e) => setLimitPrice(e.target.value)} placeholder="Limit" />
          <select aria-label="Strategy" className="fin-input" value={strategy} onChange={(e) => setStrategy(e.target.value)}>
            <option value="LIMIT">LIMIT</option>
            <option value="MARKET">MARKET</option>
            <option value="TWAP">TWAP</option>
            <option value="VWAP">VWAP</option>
          </select>
          <input aria-label="Target Venue" className="fin-input" value={targetVenue} onChange={(e) => setTargetVenue(e.target.value)} placeholder="Venue" />
        </div>
        {!mfaVerified ? (
          <div className="fin-mfa-box">
            <span>Step-Up TOTP MFA required for execution:</span>
            <MfaCodeInput
              value={mfaCode}
              onChange={(val) => {
                setMfaCode(val);
                if (val.length === 6) void onVerifyMfa(val);
              }}
            />
          </div>
        ) : (
          <div className="fin-mfa-ok">
            {guardrail.allowed
              ? `MFA Verified · Ready to route ${side} ${qty} ${ticker} ($${guardrail.notional.toLocaleString()})`
              : guardrail.reasons[0]}
            {guardrail.allowed && (
              <button
                type="button"
                className="fin-btn"
                disabled={!apiClient}
                onClick={async () => {
                  if (!apiClient) return;
                  try {
                    const res = await apiClient.submitOrder({
                      clientOrderId: `ORD-${Date.now()}`,
                      accountId,
                      instrumentId: ticker,
                      side,
                      quantity: Number(qty) || 0,
                      limitPrice: numericPrice,
                      decisionPrice: livePrice || numericPrice,
                      strategy,
                      targetVenue,
                      mfaCode,
                    });
                    setOrderStatus(`${res.state} · ${res.orderId}${res.rejectReason ? ` (${res.rejectReason})` : ''}`);
                  } catch (err) {
                    setOrderStatus(err instanceof Error ? err.message : 'Order submission failed');
                  }
                }}
              >
                Submit Order
              </button>
            )}
            {orderStatus && <div className="fin-mfe-kpis"><span>{orderStatus}</span></div>}
          </div>
        )}
      </div>
    </div>
  );
}
