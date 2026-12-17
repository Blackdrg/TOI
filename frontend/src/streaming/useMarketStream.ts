import { useEffect, useState } from 'react';
import { TickIndexedDbCache, type TickData } from './tickCache';

const cache = new TickIndexedDbCache();

export function useMarketStream(initialSymbols: string[] = ['NVDA', 'AAPL', 'MSFT']) {
  const [ticks, setTicks] = useState<Record<string, TickData>>(() => {
    const init: Record<string, TickData> = {};
    for (const sym of initialSymbols) {
      init[sym] = {
        symbol: sym,
        price: sym === 'NVDA' ? 138.42 : sym === 'AAPL' ? 229.15 : 441.8,
        bid: 0,
        ask: 0,
        seq: 0,
        timestampMs: Date.now(),
      };
    }
    return init;
  });

  useEffect(() => {
    let active = true;
    cache.getAllTicks().then((cached) => {
      if (!active || cached.length === 0) return;
      setTicks((prev) => {
        const next = { ...prev };
        for (const t of cached) next[t.symbol] = t;
        return next;
      });
    });

    if (typeof SharedWorker !== 'undefined') {
      try {
        const worker = new SharedWorker(new URL('./streamWorker.ts', import.meta.url), { type: 'module' });
        worker.port.onmessage = (e: MessageEvent) => {
          const msg = e.data as { type: string; ticks?: TickData[] };
          if ((msg.type === 'TICK_BATCH' || msg.type === 'SNAPSHOT') && msg.ticks && msg.ticks.length > 0) {
            cache.putTicks(msg.ticks);
            setTicks((prev) => {
              const next = { ...prev };
              for (const t of msg.ticks!) next[t.symbol] = t;
              return next;
            });
          }
        };
        worker.port.start();
        return () => {
          active = false;
          worker.port.close();
        };
      } catch {
        // Fallback when SharedWorker is unavailable in test/sandboxed environments
      }
    }

    return () => {
      active = false;
    };
  }, []);

  return ticks;
}
