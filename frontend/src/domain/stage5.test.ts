import { describe, expect, it } from 'vitest';
import { runWhatIfSimulation } from './whatIfEngine';
import { evaluatePreTradeGuardrails } from './preTradeGuardrails';

describe('Stage 5: What-If Simulation & Pre-Trade Guardrails', () => {
  it('computes stressed P&L, VaR(99%), and breach flag', () => {
    const res = runWhatIfSimulation(
      [{ symbol: 'NVDA', marketValue: 1_000_000, beta: 1.5, baseVar99: 20_000 }],
      { equityShockPct: -10, volShockPct: 20, ratesShockBps: 0 },
      50_000
    );
    expect(res.stressedPnl).toBe(-150_000);
    expect(res.stressedVar99).toBeGreaterThan(50_000);
    expect(res.breach).toBe(true);
  });

  it('blocks orders when kill-switch is armed, MFA is missing, or collar is breached', () => {
    const blocked = evaluatePreTradeGuardrails({
      symbol: 'NVDA',
      side: 'BUY',
      qty: 1000,
      limitPrice: 160,
      referencePrice: 138,
      mfaVerified: false,
      killSwitchActive: true,
    });
    expect(blocked.allowed).toBe(false);
    expect(blocked.reasons.length).toBeGreaterThanOrEqual(3);

    const allowed = evaluatePreTradeGuardrails({
      symbol: 'NVDA',
      side: 'BUY',
      qty: 100,
      limitPrice: 138.5,
      referencePrice: 138.42,
      mfaVerified: true,
      killSwitchActive: false,
    });
    expect(allowed.allowed).toBe(true);
    expect(allowed.reasons.length).toBe(0);
  });
});
