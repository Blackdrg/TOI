import React from 'react';
import type * as echarts from 'echarts';
import { EChartBase } from './EChartBase';

/**
 * ACF / PACF Correlogram with ±1.96 / sqrt(N) Bartlett significance bands.
 */
export const AcfPacfCorrelogram: React.FC<{
  lags: number[];
  values: number[];
  sampleSize: number;
  title?: string;
  width: number;
  height: number;
}> = ({ lags, values, sampleSize, title = 'ACF', width, height }) => {
  const band = sampleSize > 0 ? Number((1.96 / Math.sqrt(sampleSize)).toFixed(4)) : 0.2;

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: lags.map((l) => `L${l}`) },
    yAxis: { type: 'value', min: -1, max: 1, name: title },
    series: [
      {
        name: title,
        type: 'bar',
        barWidth: 4,
        itemStyle: { color: '#6366f1' },
        data: values,
        markLine: {
          symbol: 'none',
          lineStyle: { color: '#f59e0b', type: 'dashed' },
          data: [{ yAxis: band }, { yAxis: -band }],
        },
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

export interface RegimeSpan {
  start: string;
  end: string;
  regime: 'Low Vol' | 'High Vol' | 'Crisis';
}

const REGIME_COLORS: Record<RegimeSpan['regime'], string> = {
  'Low Vol': 'rgba(16, 185, 129, 0.14)',
  'High Vol': 'rgba(245, 158, 11, 0.16)',
  Crisis: 'rgba(239, 68, 68, 0.22)',
};

/** Markov Regime-Switching Timeline overlaid on asset price/returns. */
export const MarkovRegimeTimelineChart: React.FC<{
  timestamps: string[];
  values: number[];
  regimes: RegimeSpan[];
  width: number;
  height: number;
}> = ({ timestamps, values, regimes, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: timestamps },
    yAxis: { type: 'value', scale: true },
    series: [
      {
        type: 'line',
        showSymbol: false,
        lineStyle: { width: 1.5, color: '#e5e7eb' },
        data: values,
        markArea: {
          silent: true,
          data: regimes.map((r) => [
            { xAxis: r.start, itemStyle: { color: REGIME_COLORS[r.regime] } },
            { xAxis: r.end },
          ]),
        },
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** L2/L3 Order Book Heatmap (time × price × resting liquidity). */
export const OrderBookHeatmapChart: React.FC<{
  timestamps: string[];
  priceLevels: string[];
  /** [timeIdx, priceIdx, size] */
  cells: Array<[number, number, number]>;
  width: number;
  height: number;
}> = ({ timestamps, priceLevels, cells, width, height }) => {
  const maxVal = Math.max(...cells.map((c) => c[2]), 1);
  const option: echarts.EChartsOption = {
    tooltip: { position: 'top' },
    grid: { left: 56, right: 20, top: 16, bottom: 32, containLabel: true },
    xAxis: { type: 'category', data: timestamps },
    yAxis: { type: 'category', data: priceLevels },
    visualMap: {
      min: 0,
      max: maxVal,
      show: false,
      inRange: { color: ['#111827', '#1d4ed8', '#f59e0b', '#ef4444'] },
    },
    series: [{ type: 'heatmap', data: cells }],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Price Impact / Slippage Curve (execution cost bps vs. order size). */
export const PriceImpactCurveChart: React.FC<{
  orderSizes: number[];
  impactBps: number[];
  width: number;
  height: number;
}> = ({ orderSizes, impactBps, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: orderSizes, name: 'Order Size' },
    yAxis: { type: 'value', name: 'Impact (bps)' },
    series: [
      {
        type: 'line',
        smooth: true,
        itemStyle: { color: '#f59e0b' },
        areaStyle: { color: 'rgba(245, 158, 11, 0.18)' },
        data: impactBps,
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};
