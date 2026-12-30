import { useEffect, useState } from 'react';
import { TickIndexedDbCache, type TickData } from './tickCache';
import type { ConnectionState } from './streamWorker';

const cache = new TickIndexedDbCache();

export function useMarketStream(_initialSymbols: string[] = [], authHeader?: string) {
  const [ticks, setTicks] = useState<Record<string, TickData>>({});
  const [connectionState, setConnectionState] = useState<ConnectionState>('DISCONNECTED');
  const [lastUpdateMs, setLastUpdateMs] = useState<number | null>(null);
  const [dataAgeMs, setDataAgeMs] = useState<number | null>(null);
  const [lastLatencyMs, setLastLatencyMs] = useState<number | null>(null);

  useEffect(() => {
    const timer = setInterval(() => {
      if (lastUpdateMs !== null) {
        setDataAgeMs(Math.max(0, Date.now() - lastUpdateMs));
      }
    }, 1000);
    return () => clearInterval(timer);
  }, [lastUpdateMs]);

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
          const msg = e.data as { type: string; state?: ConnectionState; ticks?: TickData[] };
          if (msg.type === 'CONNECTION_STATE' && msg.state) {
            setConnectionState(msg.state);
          } else if ((msg.type === 'TICK_BATCH' || msg.type === 'SNAPSHOT') && msg.ticks && msg.ticks.length > 0) {
            const now = Date.now();
            const newestTick = msg.ticks[msg.ticks.length - 1];
            setLastUpdateMs(now);
            setDataAgeMs(0);
            if (newestTick.timestampMs > 0) {
              setLastLatencyMs(Math.max(0, now - newestTick.timestampMs));
            }
            cache.putTicks(msg.ticks);
            setTicks((prev) => {
              const next = { ...prev };
              for (const t of msg.ticks!) next[t.symbol] = t;
              return next;
            });
          }
        };
        worker.port.start();
        const proto = typeof window !== 'undefined' && window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        const host = typeof window !== 'undefined' ? window.location.host : '127.0.0.1:8080';
        const ticketUrl = typeof window !== 'undefined' ? `${window.location.origin}/api/v1/stream/ws-ticket` : '/api/v1/stream/ws-ticket';
        worker.port.postMessage({ type: 'CONNECT', url: `${proto}//${host}/ws/stream`, ticketUrl, authHeader });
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

  return { ticks, connectionState, lastUpdateMs, dataAgeMs, lastLatencyMs };
}
