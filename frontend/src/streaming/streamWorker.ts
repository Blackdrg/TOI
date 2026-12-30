/// <reference lib="webworker" />

export type ConnectionState = 'CONNECTING' | 'CONNECTED' | 'DISCONNECTED' | 'RECONNECTING';

const ports = new Set<MessagePort>();
let latestTicks: Record<string, { symbol: string; price: number; bid: number; ask: number; seq: number; timestampMs: number; source?: string }> = {};
let lastSeq = 0;
let connectionState: ConnectionState = 'DISCONNECTED';
let ws: WebSocket | null = null;
let reconnectTimer: ReturnType<typeof setTimeout> | null = null;

function broadcast(payload: unknown) {
  for (const port of ports) {
    port.postMessage(payload);
  }
}

function setConnectionState(next: ConnectionState) {
  connectionState = next;
  broadcast({ type: 'CONNECTION_STATE', state: next });
}

async function acquireWsTicket(ticketUrl: string, authHeader?: string): Promise<string | null> {
  try {
    const res = await fetch(ticketUrl, {
      method: 'POST',
      credentials: 'include',
      headers: authHeader ? { Authorization: authHeader } : undefined
    });
    if (!res.ok) return null;
    const json = (await res.json()) as { ticket?: string; data?: { ticket?: string } };
    return json.ticket ?? json.data?.ticket ?? null;
  } catch {
    return null;
  }
}

async function connectWebSocket(url: string, ticketUrl = '/api/v1/stream/ws-ticket', authHeader?: string) {
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) {
    return;
  }
  setConnectionState(lastSeq > 0 ? 'RECONNECTING' : 'CONNECTING');
  const ticket = await acquireWsTicket(ticketUrl, authHeader);
  if (!ticket) {
    setConnectionState('DISCONNECTED');
    if (!reconnectTimer) {
      reconnectTimer = setTimeout(() => {
        reconnectTimer = null;
        void connectWebSocket(url, ticketUrl, authHeader);
      }, 2000);
    }
    return;
  }
  try {
    ws = new WebSocket(url);
    ws.onopen = () => {
      ws?.send(JSON.stringify({ type: 'auth', ticket }));
      setConnectionState('CONNECTED');
      if (lastSeq > 0) {
        ws?.send(JSON.stringify({ type: 'gap', sinceSeq: lastSeq }));
      }
    };
    ws.onmessage = (event: MessageEvent) => {
      try {
        const msg = JSON.parse(String(event.data));
        if (msg.type === 'snapshot' && msg.ticks) {
          const tickList = Object.values(msg.ticks) as Array<{ symbol: string; price: number; bid: number; ask: number; seq: number; timestampMs: number; source?: string }>;
          for (const t of tickList) {
            latestTicks[t.symbol] = t;
            if (t.seq > lastSeq) lastSeq = t.seq;
          }
          broadcast({ type: 'SNAPSHOT', seq: lastSeq, ticks: tickList });
        } else if (msg.type === 'tick' && msg.tick) {
          const t = msg.tick;
          if (lastSeq > 0 && t.seq > lastSeq + 1) {
            ws?.send(JSON.stringify({ type: 'gap', sinceSeq: lastSeq }));
          }
          if (t.seq > lastSeq) lastSeq = t.seq;
          latestTicks[t.symbol] = t;
          broadcast({ type: 'TICK_BATCH', seq: lastSeq, ticks: [t] });
        } else if (msg.type === 'gap' && Array.isArray(msg.ticks)) {
          for (const t of msg.ticks) {
            latestTicks[t.symbol] = t;
            if (t.seq > lastSeq) lastSeq = t.seq;
          }
          broadcast({ type: 'TICK_BATCH', seq: lastSeq, ticks: msg.ticks });
        } else if (msg.type === 'heartbeat') {
          broadcast({ type: 'HEARTBEAT', seq: msg.seq, timestampMs: msg.timestampMs });
        }
      } catch {
        // ignore malformed frames
      }
    };
    ws.onclose = () => {
      setConnectionState('DISCONNECTED');
      ws = null;
      if (!reconnectTimer) {
        reconnectTimer = setTimeout(() => {
          reconnectTimer = null;
          connectWebSocket(url);
        }, 2000);
      }
    };
  } catch {
    setConnectionState('DISCONNECTED');
  }
}

(self as unknown as { onconnect: (e: MessageEvent) => void }).onconnect = (event: MessageEvent) => {
  const port = event.ports[0];
  ports.add(port);

  port.onmessage = (msg: MessageEvent) => {
    const data = msg.data as { type: string; url?: string; ticketUrl?: string; authHeader?: string; tick?: { symbol: string; price: number; bid: number; ask: number; source?: string } };
    if (data?.type === 'CONNECT' && data.url) {
      void connectWebSocket(data.url, data.ticketUrl, data.authHeader);
    } else if (data?.type === 'PUBLISH_TICK' && data.tick) {
      lastSeq += 1;
      const fullTick = { ...data.tick, seq: lastSeq, timestampMs: Date.now() };
      latestTicks[fullTick.symbol] = fullTick;
      broadcast({ type: 'TICK_BATCH', seq: lastSeq, ticks: [fullTick] });
    } else if (data?.type === 'GET_SNAPSHOT') {
      port.postMessage({ type: 'SNAPSHOT', seq: lastSeq, ticks: Object.values(latestTicks) });
    }
  };

  port.start();
  port.postMessage({ type: 'CONNECTION_STATE', state: connectionState });
  port.postMessage({ type: 'SNAPSHOT', seq: lastSeq, ticks: Object.values(latestTicks) });
};
