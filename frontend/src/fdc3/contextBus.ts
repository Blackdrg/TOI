/**
 * FDC3 2.0-aligned Desktop Agent Context Bus for cross-pane instrument & portfolio synchronization.
 */
export type Fdc3ChannelId = 'GLOBAL' | 'RED' | 'GREEN' | 'BLUE';

export interface Fdc3InstrumentContext {
  type: 'fdc3.instrument';
  name?: string;
  id: {
    ticker: string;
    instrumentId: string;
    ISIN?: string;
  };
}

export interface Fdc3PortfolioContext {
  type: 'fdc3.portfolio';
  id: {
    accountId: string;
  };
}

export type Fdc3Context = Fdc3InstrumentContext | Fdc3PortfolioContext;

type ContextListener = (ctx: Fdc3Context, channel: Fdc3ChannelId) => void;

class Fdc3ContextBus {
  private readonly channels: Record<Fdc3ChannelId, Fdc3Context | null> = {
    GLOBAL: {
      type: 'fdc3.instrument',
      name: 'Apple Inc.',
      id: { ticker: 'AAPL', instrumentId: 'INST-AAPL', ISIN: 'US0378331005' }
    },
    RED: null,
    GREEN: null,
    BLUE: null
  };

  private readonly listeners = new Set<ContextListener>();

  broadcast(channel: Fdc3ChannelId, context: Fdc3Context): void {
    this.channels[channel] = context;
    for (const listener of this.listeners) {
      listener(context, channel);
    }
  }

  getCurrentContext(channel: Fdc3ChannelId): Fdc3Context | null {
    return this.channels[channel];
  }

  subscribe(listener: ContextListener): () => void {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  }
}

export const fdc3Bus = new Fdc3ContextBus();
