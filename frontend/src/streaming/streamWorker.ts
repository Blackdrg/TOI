/// <reference lib="webworker" />

const ports = new Set<MessagePort>();
let latestTicks: Record<string, { symbol: string; price: number; bid: number; ask: number; seq: number; timestampMs: number }> = {};
let seq = 0;

function broadcast(payload: unknown) {
  for (const port of ports) {
    port.postMessage(payload);
  }
}

(self as unknown as { onconnect: (e: MessageEvent) => void }).onconnect = (event: MessageEvent) => {
  const port = event.ports[0];
  ports.add(port);

  port.onmessage = (msg: MessageEvent) => {
    const data = msg.data as { type: string; tick?: { symbol: string; price: number; bid: number; ask: number } };
    if (data?.type === 'PUBLISH_TICK' && data.tick) {
      seq += 1;
      const fullTick = { ...data.tick, seq, timestampMs: Date.now() };
      latestTicks[fullTick.symbol] = fullTick;
      broadcast({ type: 'TICK_BATCH', seq, ticks: [fullTick] });
    } else if (data?.type === 'GET_SNAPSHOT') {
      port.postMessage({ type: 'SNAPSHOT', seq, ticks: Object.values(latestTicks) });
    }
  };

  port.start();
  port.postMessage({ type: 'SNAPSHOT', seq, ticks: Object.values(latestTicks) });
};
