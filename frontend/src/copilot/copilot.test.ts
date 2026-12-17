import { describe, expect, it } from 'vitest';
import { queryCopilot } from './copilotAdapter';

describe('Stage 8: Copilot Adapter', () => {
  it('returns deterministic command suggestions for risk and order queries', async () => {
    const risk = await queryCopilot('Check NVDA VaR risk');
    expect(risk.suggestedCommand).toBe('NVDA RISK');

    const order = await queryCopilot('I want to buy NVDA order');
    expect(order.suggestedCommand).toBe('NVDA ORDER');
  });
});
