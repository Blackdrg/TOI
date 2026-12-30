import { useState } from 'react';
import type { TickData } from '../../streaming/tickCache';

export interface OrderBookWorkspaceProps {
  ticker: string;
  connectionState: string;
  tick?: TickData;
}

export function OrderBookWorkspace({ ticker, connectionState, tick }: OrderBookWorkspaceProps) {
  const [venueFilter, setVenueFilter] = useState<'ALL' | 'XNAS' | 'XNYS' | 'BATS' | 'IEX'>('ALL');
  const bid = tick?.bid ?? tick?.price ?? 0;
  const ask = tick?.ask ?? tick?.price ?? 0;
  const spread = Math.max(0, ask - bid);
  const mid = tick ? (bid + ask) / 2 : 0;

  return (
    <div className="fin-mfe-body" data-testid={`mfe-book-${ticker}`}>
      <div className="fin-sim-banner" data-testid="sim-banner-book" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <span>{connectionState.toUpperCase()} · {ticker} · {tick ? `LAST ${tick.price.toFixed(2)}` : 'NO LIVE TICKS'}</span>
        <select
          aria-label="Exchange Filter"
          className="fin-input"
          value={venueFilter}
          onChange={(e) => setVenueFilter(e.target.value as 'ALL' | 'XNAS' | 'XNYS' | 'BATS' | 'IEX')}
        >
          <option value="ALL">ALL VENUES</option>
          <option value="XNAS">XNAS</option>
          <option value="XNYS">XNYS</option>
          <option value="BATS">BATS</option>
          <option value="IEX">IEX</option>
        </select>
      </div>
      {tick ? (
        <>
          <div className="fin-mfe-kpis">
            <span>Bid: <strong className="fin-tabular">{bid.toFixed(2)}</strong></span>
            <span>Mid: <strong className="fin-tabular">{mid.toFixed(2)}</strong></span>
            <span>Ask: <strong className="fin-tabular">{ask.toFixed(2)}</strong></span>
            <span>Spread: <strong className="fin-tabular">{spread.toFixed(4)}</strong></span>
            <span>Venue: <strong>{(tick as { source?: string }).source ?? 'XNAS'}</strong></span>
          </div>
          <div className="fin-mfe-kpis">
            <span>L2 Depth: <strong>Awaiting depth feed</strong></span>
          </div>
        </>
      ) : (
        <div className="fin-mfe-kpis">
          <span>Awaiting live market data stream for {ticker}.</span>
        </div>
      )}
    </div>
  );
}
