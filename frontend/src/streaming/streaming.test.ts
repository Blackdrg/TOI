import { describe, expect, it } from 'vitest';
import { TickIndexedDbCache } from './tickCache';

describe('Stage 4: Streaming Cache', () => {
  it('stores and retrieves tick snapshots via TickIndexedDbCache', async () => {
    const cache = new TickIndexedDbCache();
    await cache.putTicks([
      { symbol: 'NVDA', price: 140.5, bid: 140.48, ask: 140.52, seq: 1, timestampMs: 1000 },
      { symbol: 'AAPL', price: 230.1, bid: 230.08, ask: 230.12, seq: 2, timestampMs: 1001 },
    ]);

    const all = await cache.getAllTicks();
    expect(all.length).toBe(2);
    expect(all.find((t) => t.symbol === 'NVDA')?.price).toBe(140.5);
  });
});
