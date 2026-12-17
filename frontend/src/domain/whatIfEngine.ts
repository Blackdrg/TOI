export interface PositionExposure {
  symbol: string;
  marketValue: number;
  beta: number;
  baseVar99: number;
}

export interface ShockScenario {
  equityShockPct: number; // e.g. -10 for -10%
  volShockPct: number;    // e.g. +25 for +25%
  ratesShockBps: number;  // e.g. +50 for +50bps
}

export interface WhatIfResult {
  stressedPnl: number;
  stressedVar99: number;
  breach: boolean;
  limit: number;
}

export function runWhatIfSimulation(
  positions: PositionExposure[],
  scenario: ShockScenario,
  varLimit: number = 75000
): WhatIfResult {
  let stressedPnl = 0;
  let stressedVar99 = 0;

  for (const pos of positions) {
    const eqImpact = pos.marketValue * pos.beta * (scenario.equityShockPct / 100);
    const volImpact = Math.abs(pos.baseVar99) * (scenario.volShockPct / 100) * 0.35;
    const rateImpact = pos.marketValue * (scenario.ratesShockBps / 10000) * -0.15;

    stressedPnl += eqImpact + rateImpact;
    stressedVar99 += Math.abs(pos.baseVar99) + volImpact + Math.abs(eqImpact) * 0.25;
  }

  return {
    stressedPnl: Math.round(stressedPnl),
    stressedVar99: Math.round(stressedVar99),
    breach: stressedVar99 > varLimit,
    limit: varLimit,
  };
}
