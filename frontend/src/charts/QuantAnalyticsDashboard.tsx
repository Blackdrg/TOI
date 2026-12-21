import React, { useState } from 'react';
import { ChartCard } from './ChartCard';
import { BarChart, WaterfallChart } from './ComparisonCharts';
import { PieDonutChart, TreemapChart } from './HierarchyCharts';
import { PriceActionChart } from './PriceActionCharts';
import { CorrelationHeatmap, OrderBookDepthChart, RadialGaugeChart } from './MatrixAndDepthCharts';
import { DrawdownChart, HistogramKdeChart, VarDistributionChart } from './StatisticalCharts';
import {
  GreeksSensitivityChart,
  ImpliedVolatilitySurface3D,
  VolatilityTermStructureChart,
} from './Derivatives3DCharts';
import {
  AcfPacfCorrelogram,
  MarkovRegimeTimelineChart,
  PriceImpactCurveChart,
} from './RegimeAndMicrostructureCharts';

type TabId = 'overview' | 'price' | 'stats' | 'derivatives' | 'microstructure';

const TABS: Array<{ id: TabId; label: string }> = [
  { id: 'overview', label: 'Overview & Attribution' },
  { id: 'price', label: 'Price & Depth' },
  { id: 'stats', label: 'Statistical & VaR' },
  { id: 'derivatives', label: 'Derivatives & 3D IV' },
  { id: 'microstructure', label: 'Regimes & Microstructure' },
];

const SAMPLE_RETURNS = [
  -0.032, -0.021, -0.015, -0.011, -0.008, -0.004, -0.002, 0.001, 0.003, 0.005,
  0.007, 0.009, 0.012, 0.014, 0.018, 0.022, -0.006, 0.004, 0.002, -0.001,
];

/**
 * Interactive Quant & Financial Analytics Dashboard showcasing all 6 charting phases.
 */
export const QuantAnalyticsDashboard: React.FC = () => {
  const [tab, setTab] = useState<TabId>('overview');

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12, padding: 12 }}>
      <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
        {TABS.map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => setTab(t.id)}
            style={{
              padding: '6px 12px',
              fontSize: 12,
              fontWeight: 600,
              borderRadius: 4,
              border: '1px solid var(--fin-border, #374151)',
              background: tab === t.id ? 'var(--fin-accent, #6366f1)' : 'var(--fin-surface-elevated, #1f2937)',
              color: '#f9fafb',
              cursor: 'pointer',
            }}
          >
            {t.label}
          </button>
        ))}
      </div>

      {tab === 'overview' && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(360px, 1fr))', gap: 12 }}>
          <ChartCard title="P&L Attribution Waterfall" minHeight={260}>
            {({ width, height }) => (
              <WaterfallChart
                width={width}
                height={height}
                items={[
                  { label: 'Start', value: 100, isTotal: true },
                  { label: 'Equities', value: 24 },
                  { label: 'FX', value: -8 },
                  { label: 'Rates', value: 12 },
                  { label: 'Fees', value: -4 },
                  { label: 'End', value: 124, isTotal: true },
                ]}
              />
            )}
          </ChartCard>

          <ChartCard title="Desk Exposure (100% Stacked)" minHeight={260}>
            {({ width, height }) => (
              <BarChart
                width={width}
                height={height}
                variant="stacked100"
                categories={['Q1', 'Q2', 'Q3', 'Q4']}
                series={[
                  { name: 'Equities', data: [45, 50, 40, 55] },
                  { name: 'Rates', data: [35, 30, 38, 25] },
                  { name: 'FX', data: [20, 20, 22, 20] },
                ]}
              />
            )}
          </ChartCard>

          <ChartCard title="Asset Allocation Donut" minHeight={260}>
            {({ width, height }) => (
              <PieDonutChart
                width={width}
                height={height}
                data={[
                  { name: 'US Equities', value: 42 },
                  { name: 'Treasuries', value: 28 },
                  { name: 'Credit', value: 18 },
                  { name: 'Commodities', value: 12 },
                ]}
              />
            )}
          </ChartCard>

          <ChartCard title="Risk Weight Treemap" minHeight={260}>
            {({ width, height }) => (
              <TreemapChart
                width={width}
                height={height}
                data={[
                  {
                    name: 'Tech',
                    children: [
                      { name: 'AAPL', value: 30 },
                      { name: 'MSFT', value: 25 },
                    ],
                  },
                  {
                    name: 'Financials',
                    children: [
                      { name: 'JPM', value: 20 },
                      { name: 'GS', value: 15 },
                    ],
                  },
                ]}
              />
            )}
          </ChartCard>
        </div>
      )}

      {tab === 'price' && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(360px, 1fr))', gap: 12 }}>
          <ChartCard title="Price Action (Candlestick + Volume)" minHeight={300}>
            {({ width, height }) => (
              <PriceActionChart
                width={width}
                height={height}
                bars={[
                  { time: '2026-12-01', open: 100, high: 104, low: 99, close: 103, volume: 1200 },
                  { time: '2026-12-02', open: 103, high: 106, low: 101, close: 105, volume: 1500 },
                  { time: '2026-12-03', open: 105, high: 105, low: 100, close: 101, volume: 1800 },
                  { time: '2026-12-04', open: 101, high: 107, low: 100, close: 106, volume: 2100 },
                ]}
              />
            )}
          </ChartCard>

          <ChartCard title="Order Book Depth" minHeight={300}>
            {({ width, height }) => (
              <OrderBookDepthChart
                width={width}
                height={height}
                bids={[
                  { price: 99.5, cumulativeSize: 400 },
                  { price: 99.8, cumulativeSize: 220 },
                  { price: 100.0, cumulativeSize: 90 },
                ]}
                asks={[
                  { price: 100.1, cumulativeSize: 110 },
                  { price: 100.3, cumulativeSize: 260 },
                  { price: 100.6, cumulativeSize: 450 },
                ]}
              />
            )}
          </ChartCard>

          <ChartCard title="Cross-Asset Correlation" minHeight={280}>
            {({ width, height }) => (
              <CorrelationHeatmap
                width={width}
                height={height}
                labels={['SPX', 'NDX', 'TLT', 'GLD']}
                matrix={[
                  [1, 0.92, -0.35, 0.12],
                  [0.92, 1, -0.3, 0.08],
                  [-0.35, -0.3, 1, 0.28],
                  [0.12, 0.08, 0.28, 1],
                ]}
              />
            )}
          </ChartCard>

          <ChartCard title="Margin Utilization" minHeight={280}>
            {({ width, height }) => <RadialGaugeChart width={width} height={height} value={68} />}
          </ChartCard>
        </div>
      )}

      {tab === 'stats' && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(360px, 1fr))', gap: 12 }}>
          <ChartCard title="Return Histogram & KDE" minHeight={280}>
            {({ width, height }) => <HistogramKdeChart width={width} height={height} values={SAMPLE_RETURNS} />}
          </ChartCard>
          <ChartCard title="VaR & Expected Shortfall (95%)" minHeight={280}>
            {({ width, height }) => <VarDistributionChart width={width} height={height} returns={SAMPLE_RETURNS} />}
          </ChartCard>
          <ChartCard title="Underwater Drawdown" minHeight={260}>
            {({ width, height }) => (
              <DrawdownChart
                width={width}
                height={height}
                timestamps={['D1', 'D2', 'D3', 'D4', 'D5', 'D6']}
                equity={[100, 108, 102, 96, 104, 112]}
              />
            )}
          </ChartCard>
        </div>
      )}

      {tab === 'derivatives' && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(360px, 1fr))', gap: 12 }}>
          <ChartCard title="3D Implied Volatility Surface" minHeight={340}>
            {({ width, height }) => (
              <ImpliedVolatilitySurface3D
                width={width}
                height={height}
                strikes={[90, 95, 100, 105, 110]}
                expiries={[0.1, 0.25, 0.5, 1.0]}
                ivMatrix={[
                  [0.28, 0.24, 0.2, 0.22, 0.26],
                  [0.26, 0.23, 0.19, 0.21, 0.24],
                  [0.25, 0.22, 0.18, 0.2, 0.23],
                  [0.24, 0.21, 0.18, 0.19, 0.22],
                ]}
              />
            )}
          </ChartCard>

          <ChartCard title="Volatility Term Structure" minHeight={280}>
            {({ width, height }) => (
              <VolatilityTermStructureChart
                width={width}
                height={height}
                expiries={['1M', '3M', '6M', '1Y', '2Y']}
                ivs={[22.4, 20.1, 18.8, 18.2, 17.9]}
              />
            )}
          </ChartCard>

          <ChartCard title="Greeks Sensitivity (Delta & Gamma)" minHeight={280}>
            {({ width, height }) => (
              <GreeksSensitivityChart
                width={width}
                height={height}
                spots={[90, 95, 100, 105, 110]}
                series={[
                  { name: 'Delta', data: [0.15, 0.35, 0.52, 0.72, 0.88] },
                  { name: 'Gamma', data: [0.02, 0.05, 0.08, 0.05, 0.02] },
                ]}
              />
            )}
          </ChartCard>
        </div>
      )}

      {tab === 'microstructure' && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(360px, 1fr))', gap: 12 }}>
          <ChartCard title="Markov Regime-Switching Timeline" minHeight={280}>
            {({ width, height }) => (
              <MarkovRegimeTimelineChart
                width={width}
                height={height}
                timestamps={['T1', 'T2', 'T3', 'T4', 'T5', 'T6']}
                values={[100, 102, 98, 91, 95, 103]}
                regimes={[
                  { start: 'T1', end: 'T3', regime: 'Low Vol' },
                  { start: 'T3', end: 'T5', regime: 'Crisis' },
                  { start: 'T5', end: 'T6', regime: 'High Vol' },
                ]}
              />
            )}
          </ChartCard>

          <ChartCard title="ACF Correlogram" minHeight={280}>
            {({ width, height }) => (
              <AcfPacfCorrelogram
                width={width}
                height={height}
                lags={[1, 2, 3, 4, 5, 6]}
                values={[0.42, 0.18, -0.05, 0.08, -0.12, 0.03]}
                sampleSize={120}
              />
            )}
          </ChartCard>

          <ChartCard title="Price Impact / Slippage Curve" minHeight={280}>
            {({ width, height }) => (
              <PriceImpactCurveChart
                width={width}
                height={height}
                orderSizes={[1000, 5000, 10000, 25000, 50000]}
                impactBps={[1.2, 3.8, 7.5, 16.4, 31.0]}
              />
            )}
          </ChartCard>
        </div>
      )}
    </div>
  );
};
