import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/react';
import React from 'react';
import { ChartCard } from './ChartCard';
import {
  computeHistogram,
  computeKDE,
  computeBoxPlot,
  computeDrawdown,
  computeRollingSharpe,
} from './statsUtils';

describe('statsUtils', () => {
  it('computes histogram bins with density', () => {
    const bins = computeHistogram([1, 2, 2, 3, 4], 2);
    expect(bins).toHaveLength(2);
    expect(bins[0].count + bins[1].count).toBe(5);
    expect(bins[0].density).toBeGreaterThan(0);
  });

  it('computes Gaussian KDE', () => {
    const kde = computeKDE([10, 11, 12, 13, 14], 10);
    expect(kde).toHaveLength(10);
    expect(kde.every((pt) => pt.y > 0)).toBe(true);
  });

  it('computes box plot stats with outliers', () => {
    const box = computeBoxPlot([1, 2, 3, 4, 5, 100]);
    expect(box.median).toBe(3.5);
    expect(box.outliers).toEqual([100]);
  });

  it('computes drawdown series', () => {
    const dd = computeDrawdown([100, 120, 90, 120]);
    expect(dd[0]).toBe(0);
    expect(dd[1]).toBe(0);
    expect(dd[2]).toBeCloseTo(-0.25);
    expect(dd[3]).toBe(0);
  });

  it('computes rolling Sharpe ratio', () => {
    const sharpe = computeRollingSharpe([0.01, 0.02, 0.01, 0.03], 2, 252);
    expect(sharpe[0]).toBeNull();
    expect(sharpe[1]).toBeGreaterThan(0);
  });
});

describe('ChartCard', () => {
  it('renders title and loading state', () => {
    render(
      <ChartCard title="IV Surface" subtitle="Strike x Expiry" loading>
        {() => <div>canvas</div>}
      </ChartCard>
    );
    expect(screen.getByText('IV Surface')).toBeInTheDocument();
    expect(screen.getByText('Strike x Expiry')).toBeInTheDocument();
    expect(screen.getByText('Loading chart…')).toBeInTheDocument();
  });

  it('renders empty state', () => {
    render(
      <ChartCard title="Order Book" empty emptyMessage="No depth">
        {() => <div>canvas</div>}
      </ChartCard>
    );
    expect(screen.getByText('No depth')).toBeInTheDocument();
  });
});
