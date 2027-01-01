import React, { createContext, useContext, type ReactNode } from 'react';
import { useMarketStream } from './useMarketStream';

type StreamState = ReturnType<typeof useMarketStream>;

export interface MarketStreamContextValue {
  connectionState: StreamState['connectionState'];
  ticks: StreamState['ticks'];
}

const MarketStreamContext = createContext<MarketStreamContextValue>({
  connectionState: 'DISCONNECTED',
  ticks: {},
});

const DEFAULT_SYMBOLS = ['NVDA', 'AAPL', 'MSFT', 'TSLA', 'AMZN'];

export const MarketStreamProvider: React.FC<{
  symbols?: string[];
  children: ReactNode;
}> = ({ symbols = DEFAULT_SYMBOLS, children }) => {
  const stream = useMarketStream(symbols);
  return (
    <MarketStreamContext.Provider value={{ connectionState: stream.connectionState, ticks: stream.ticks }}>
      {children}
    </MarketStreamContext.Provider>
  );
};

export function useMarketStreamContext(): MarketStreamContextValue {
  return useContext(MarketStreamContext);
}
