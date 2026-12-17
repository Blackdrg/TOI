export interface TickData {
  symbol: string;
  price: number;
  bid: number;
  ask: number;
  seq: number;
  timestampMs: number;
}

const DB_NAME = 'finops_stream_cache';
const STORE_NAME = 'ticks';
const DB_VERSION = 1;

/**
 * Persists and retrieves latest tick snapshots in IndexedDB (with in-memory fallback for JSDOM/SSR).
 */
export class TickIndexedDbCache {
  private memoryFallback = new Map<string, TickData>();

  private openDb(): Promise<IDBDatabase | null> {
    if (typeof indexedDB === 'undefined') {
      return Promise.resolve(null);
    }
    return new Promise((resolve) => {
      try {
        const req = indexedDB.open(DB_NAME, DB_VERSION);
        req.onupgradeneeded = () => {
          const db = req.result;
          if (!db.objectStoreNames.contains(STORE_NAME)) {
            db.createObjectStore(STORE_NAME, { keyPath: 'symbol' });
          }
        };
        req.onsuccess = () => resolve(req.result);
        req.onerror = () => resolve(null);
      } catch {
        resolve(null);
      }
    });
  }

  async putTicks(ticks: TickData[]): Promise<void> {
    for (const t of ticks) {
      this.memoryFallback.set(t.symbol, t);
    }
    const db = await this.openDb();
    if (!db) return;

    await new Promise<void>((resolve) => {
      const tx = db.transaction(STORE_NAME, 'readwrite');
      const store = tx.objectStore(STORE_NAME);
      for (const t of ticks) {
        store.put(t);
      }
      tx.oncomplete = () => resolve();
      tx.onerror = () => resolve();
    });
  }

  async getAllTicks(): Promise<TickData[]> {
    const db = await this.openDb();
    if (!db) {
      return Array.from(this.memoryFallback.values());
    }
    return new Promise((resolve) => {
      const tx = db.transaction(STORE_NAME, 'readonly');
      const store = tx.objectStore(STORE_NAME);
      const req = store.getAll();
      req.onsuccess = () => resolve((req.result as TickData[]) ?? []);
      req.onerror = () => resolve(Array.from(this.memoryFallback.values()));
    });
  }
}
