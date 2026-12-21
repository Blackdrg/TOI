import React from 'react';
import type * as echarts from 'echarts';
import { EChartBase } from './EChartBase';
import {
  cleanSorted,
  computeBoxPlot,
  computeDrawdown,
  computeHistogram,
  computeKDE,
  quantile,
} from './statsUtils';

/** Histogram with optional Gaussian KDE / Bell Curve density overlay. */
export const HistogramKdeChart: React.FC<{
  values: number[];
  bins?: number;
  showKde?: boolean;
  width: number;
  height: number;
}> = ({ values, bins = 20, showKde = true, width, height }) => {
  const hist = computeHistogram(values, bins);
  const kde = showKde ? computeKDE(values, 64) : [];

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'value', scale: true },
    yAxis: { type: 'value', name: 'Density' },
    series: [
      {
        name: 'Histogram',
        type: 'bar',
        barWidth: '90%',
        itemStyle: { color: 'rgba(99, 102, 241, 0.45)' },
        data: hist.map((b) => [(b.x0 + b.x1) / 2, Number(b.density.toFixed(4))]),
      },
      ...(showKde
        ? [
            {
              name: 'KDE',
              type: 'line' as const,
              smooth: true,
              showSymbol: false,
              lineStyle: { width: 2, color: '#f59e0b' },
              data: kde.map((pt) => [pt.x, Number(pt.y.toFixed(4))]),
            },
          ]
        : []),
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Cumulative Distribution Function (CDF) chart. */
export const CdfChart: React.FC<{
  values: number[];
  width: number;
  height: number;
}> = ({ values, width, height }) => {
  const sorted = cleanSorted(values);
  const n = sorted.length || 1;
  const data = sorted.map((v, i) => [v, Number(((i + 1) / n).toFixed(4))]);

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'value', scale: true },
    yAxis: { type: 'value', min: 0, max: 1, name: 'CDF' },
    series: [{ type: 'line', step: 'end', showSymbol: false, data }],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Box & Whisker plot across multiple named series. */
export const BoxPlotChart: React.FC<{
  groups: Array<{ name: string; values: number[] }>;
  width: number;
  height: number;
}> = ({ groups, width, height }) => {
  const boxData = groups.map((g) => {
    const s = computeBoxPlot(g.values);
    return [s.min, s.q1, s.median, s.q3, s.max];
  });

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'item' },
    grid: { left: 48, right: 20, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: groups.map((g) => g.name) },
    yAxis: { type: 'value', scale: true },
    series: [{ type: 'boxplot', data: boxData }],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** P&L / Return Distribution with VaR and Expected Shortfall (CVaR) markers. */
export const VarDistributionChart: React.FC<{
  returns: number[];
  confidence?: number;
  width: number;
  height: number;
}> = ({ returns, confidence = 0.95, width, height }) => {
  const sorted = cleanSorted(returns);
  const alpha = 1 - confidence;
  const varThreshold = quantile(sorted, alpha);
  const tail = sorted.filter((v) => v <= varThreshold);
  const cvar = tail.length > 0 ? tail.reduce((s, v) => s + v, 0) / tail.length : varThreshold;
  const hist = computeHistogram(returns, 24);

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 28, bottom: 28, containLabel: true },
    xAxis: { type: 'value', scale: true },
    yAxis: { type: 'value', name: 'Count' },
    series: [
      {
        name: 'P&L',
        type: 'bar',
        data: hist.map((b) => ({
          value: [(b.x0 + b.x1) / 2, b.count],
          itemStyle: {
            color: (b.x0 + b.x1) / 2 <= varThreshold ? '#ef4444' : '#6366f1',
          },
        })),
        markLine: {
          symbol: 'none',
          data: [
            { xAxis: varThreshold, name: `VaR (${(confidence * 100).toFixed(0)}%)`, lineStyle: { color: '#f59e0b' } },
            { xAxis: cvar, name: 'CVaR / ES', lineStyle: { color: '#ef4444', type: 'dashed' } },
          ],
        },
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Underwater Drawdown Area Chart. */
export const DrawdownChart: React.FC<{
  timestamps: string[];
  equity: number[];
  width: number;
  height: number;
}> = ({ timestamps, equity, width, height }) => {
  const dd = computeDrawdown(equity).map((v) => Number((v * 100).toFixed(2)));

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis', valueFormatter: (v) => `${v}%` },
    grid: { left: 48, right: 20, top: 20, bottom: 28, containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: timestamps },
    yAxis: { type: 'value', max: 0, axisLabel: { formatter: '{value}%' } },
    series: [
      {
        name: 'Drawdown',
        type: 'line',
        showSymbol: false,
        itemStyle: { color: '#ef4444' },
        areaStyle: { color: 'rgba(239, 68, 68, 0.25)' },
        data: dd,
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};
