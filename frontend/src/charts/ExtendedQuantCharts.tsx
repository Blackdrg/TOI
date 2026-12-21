import React from 'react';
import Plot from 'react-plotly.js';
import type * as echarts from 'echarts';
import { EChartBase } from './EChartBase';
import { cleanSorted, computeRollingSharpe, quantile } from './statsUtils';

/** Bullet chart for target vs. actual performance with qualitative ranges. */
export const BulletChart: React.FC<{
  label: string;
  actual: number;
  target: number;
  max: number;
  width: number;
  height: number;
}> = ({ label, actual, target, max, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 64, right: 20, top: 20, bottom: 24, containLabel: true },
    xAxis: { type: 'value', max },
    yAxis: { type: 'category', data: [label] },
    series: [
      {
        name: 'Range',
        type: 'bar',
        barWidth: 22,
        silent: true,
        itemStyle: { color: 'rgba(148, 163, 184, 0.2)' },
        data: [max],
        z: 1,
      },
      {
        name: 'Actual',
        type: 'bar',
        barWidth: 10,
        barGap: '-73%',
        itemStyle: { color: '#6366f1' },
        data: [actual],
        z: 2,
      },
      {
        name: 'Target',
        type: 'scatter',
        symbol: 'rect',
        symbolSize: [3, 22],
        itemStyle: { color: '#f59e0b' },
        data: [[target, label]],
        z: 3,
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Calendar Matrix Heatmap for daily P&L or realized volatility. */
export const CalendarMatrixChart: React.FC<{
  year: string;
  data: Array<[string, number]>;
  width: number;
  height: number;
}> = ({ year, data, width, height }) => {
  const maxAbs = Math.max(...data.map((d) => Math.abs(d[1])), 1);
  const option: echarts.EChartsOption = {
    tooltip: { position: 'top' },
    visualMap: {
      min: -maxAbs,
      max: maxAbs,
      show: false,
      inRange: { color: ['#ef4444', '#1f2937', '#10b981'] },
    },
    calendar: {
      top: 28,
      left: 36,
      right: 16,
      cellSize: ['auto', 14],
      range: year,
      itemStyle: { borderWidth: 1, borderColor: '#111827' },
      yearLabel: { show: false },
    },
    series: [{ type: 'heatmap', coordinateSystem: 'calendar', data }],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Violin Plot showing full distribution density across groups. */
export const ViolinPlotChart: React.FC<{
  groups: Array<{ name: string; values: number[] }>;
  width: number;
  height: number;
}> = ({ groups, width, height }) => (
  <Plot
    data={groups.map((g) => ({
      type: 'violin',
      y: g.values,
      name: g.name,
      box: { visible: true },
      meanline: { visible: true },
    }))}
    layout={{
      width,
      height,
      margin: { l: 40, r: 16, t: 16, b: 32 },
      paper_bgcolor: 'transparent',
      plot_bgcolor: 'transparent',
      font: { color: '#9ca3af', size: 10 },
      showlegend: false,
    }}
    config={{ displayModeBar: false, responsive: true }}
  />
);

/** QQ-Plot comparing empirical quantiles against theoretical Normal quantiles. */
export const QQPlotChart: React.FC<{
  values: number[];
  width: number;
  height: number;
}> = ({ values, width, height }) => {
  const sorted = cleanSorted(values);
  const n = sorted.length || 1;
  const mean = sorted.reduce((s, v) => s + v, 0) / n;
  const std = Math.sqrt(sorted.reduce((s, v) => s + (v - mean) ** 2, 0) / n) || 1;

  // Approximate inverse normal (Beasley-Springer-Moro)
  const normInv = (p: number) => {
    const t = Math.sqrt(-2 * Math.log(p < 0.5 ? p : 1 - p));
    const c0 = 2.515517;
    const c1 = 0.802853;
    const c2 = 0.010328;
    const d1 = 1.432788;
    const d2 = 0.189269;
    const d3 = 0.001308;
    const z = t - (c0 + c1 * t + c2 * t * t) / (1 + d1 * t + d2 * t * t + d3 * t * t * t);
    return p < 0.5 ? -z : z;
  };

  const pts = sorted.map((v, i) => {
    const p = (i + 0.5) / n;
    return [Number(normInv(p).toFixed(3)), Number(((v - mean) / std).toFixed(3))];
  });

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'item' },
    grid: { left: 48, right: 20, top: 20, bottom: 28, containLabel: true },
    xAxis: { type: 'value', name: 'Theoretical Z' },
    yAxis: { type: 'value', name: 'Sample Z' },
    series: [
      { type: 'scatter', symbolSize: 6, itemStyle: { color: '#6366f1' }, data: pts },
      {
        type: 'line',
        showSymbol: false,
        lineStyle: { color: '#f59e0b', type: 'dashed' },
        data: [
          [-3, -3],
          [3, 3],
        ],
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Rolling Sharpe & Sortino Ratio Chart. */
export const RollingSharpeSortinoChart: React.FC<{
  timestamps: string[];
  returns: number[];
  window?: number;
  width: number;
  height: number;
}> = ({ timestamps, returns, window = 20, width, height }) => {
  const sharpe = computeRollingSharpe(returns, window);
  const sortino = returns.map((_, i) => {
    if (i + 1 < window) return null;
    const slice = returns.slice(i + 1 - window, i + 1);
    const mean = slice.reduce((s, v) => s + v, 0) / window;
    const down = slice.filter((v) => v < 0);
    const downDev = Math.sqrt(down.reduce((s, v) => s + v * v, 0) / Math.max(down.length, 1));
    return downDev === 0 ? 0 : Number(((mean / downDev) * Math.sqrt(252)).toFixed(2));
  });

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    legend: { top: 4 },
    grid: { left: 48, right: 20, top: 36, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: timestamps },
    yAxis: { type: 'value', scale: true },
    series: [
      { name: 'Rolling Sharpe', type: 'line', showSymbol: false, data: sharpe },
      { name: 'Rolling Sortino', type: 'line', showSymbol: false, data: sortino },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Bootstrapping Simulation Fan (5th, 50th, 95th percentile resampled paths). */
export const BootstrappingSimulationChart: React.FC<{
  steps: string[];
  paths: number[][];
  width: number;
  height: number;
}> = ({ steps, paths, width, height }) => {
  const p5: number[] = [];
  const p50: number[] = [];
  const p95: number[] = [];

  for (let t = 0; t < steps.length; t++) {
    const col = cleanSorted(paths.map((p) => p[t] ?? 0));
    p5.push(quantile(col, 0.05));
    p50.push(quantile(col, 0.5));
    p95.push(quantile(col, 0.95));
  }

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    legend: { top: 4 },
    grid: { left: 48, right: 20, top: 36, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: steps },
    yAxis: { type: 'value', scale: true },
    series: [
      { name: 'P5', type: 'line', showSymbol: false, lineStyle: { type: 'dashed', color: '#ef4444' }, data: p5 },
      { name: 'Median', type: 'line', showSymbol: false, lineStyle: { width: 2, color: '#6366f1' }, data: p50 },
      { name: 'P95', type: 'line', showSymbol: false, lineStyle: { type: 'dashed', color: '#10b981' }, data: p95 },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Renko Chart (noise-filtered brick chart). */
export const RenkoChart: React.FC<{
  bricks: Array<{ index: number; open: number; close: number }>;
  width: number;
  height: number;
}> = ({ bricks, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 20, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: bricks.map((b) => `#${b.index}`) },
    yAxis: { type: 'value', scale: true },
    series: [
      {
        type: 'bar',
        data: bricks.map((b) => ({
          value: b.close,
          itemStyle: { color: b.close >= b.open ? '#10b981' : '#ef4444' },
        })),
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Point & Figure (X/O) Chart. */
export const PointAndFigureChart: React.FC<{
  columns: Array<{ col: number; type: 'X' | 'O'; levels: number[] }>;
  width: number;
  height: number;
}> = ({ columns, width, height }) => {
  const xPts: Array<[number, number]> = [];
  const oPts: Array<[number, number]> = [];
  for (const c of columns) {
    for (const lvl of c.levels) {
      if (c.type === 'X') xPts.push([c.col, lvl]);
      else oPts.push([c.col, lvl]);
    }
  }
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'item' },
    grid: { left: 48, right: 20, top: 20, bottom: 28, containLabel: true },
    xAxis: { type: 'value', minInterval: 1 },
    yAxis: { type: 'value', scale: true },
    series: [
      { name: 'X', type: 'scatter', symbol: 'path://M-4,-4L4,4M4,-4L-4,4', symbolSize: 10, itemStyle: { color: '#10b981' }, data: xPts },
      { name: 'O', type: 'scatter', symbol: 'emptyCircle', symbolSize: 10, itemStyle: { color: '#ef4444' }, data: oPts },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Volume Profile (horizontal volume-at-price histogram). */
export const VolumeProfileChart: React.FC<{
  levels: Array<{ price: number; volume: number }>;
  width: number;
  height: number;
}> = ({ levels, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 56, right: 20, top: 20, bottom: 28, containLabel: true },
    xAxis: { type: 'value', name: 'Volume' },
    yAxis: { type: 'category', data: levels.map((l) => l.price.toFixed(2)) },
    series: [{ type: 'bar', itemStyle: { color: 'rgba(99, 102, 241, 0.7)' }, data: levels.map((l) => l.volume) }],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Market Profile / TPO (Time Price Opportunity) block chart. */
export const MarketProfileTpoChart: React.FC<{
  levels: Array<{ price: string; tpoCount: number }>;
  width: number;
  height: number;
}> = ({ levels, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 56, right: 20, top: 20, bottom: 28, containLabel: true },
    xAxis: { type: 'value', name: 'TPOs' },
    yAxis: { type: 'category', data: levels.map((l) => l.price) },
    series: [{ type: 'bar', itemStyle: { color: '#f59e0b' }, data: levels.map((l) => l.tpoCount) }],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** PCA Scree & Factor Loadings Chart. */
export const PcaBiplotChart: React.FC<{
  components: string[];
  explainedVariancePct: number[];
  width: number;
  height: number;
}> = ({ components, explainedVariancePct, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 20, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: components },
    yAxis: { type: 'value', name: 'Var %', max: 100 },
    series: [{ type: 'bar', itemStyle: { color: '#818cf8' }, data: explainedVariancePct }],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Hierarchical Correlogram (clustered correlation matrix). */
export const HierarchicalCorrelogramChart: React.FC<{
  labels: string[];
  matrix: number[][];
  width: number;
  height: number;
}> = ({ labels, matrix, width, height }) => {
  const data: Array<[number, number, number]> = [];
  for (let i = 0; i < labels.length; i++) {
    for (let j = 0; j < labels.length; j++) {
      data.push([j, i, Number((matrix[i]?.[j] ?? 0).toFixed(2))]);
    }
  }
  const option: echarts.EChartsOption = {
    tooltip: { position: 'top' },
    grid: { left: 64, right: 20, top: 16, bottom: 32, containLabel: true },
    xAxis: { type: 'category', data: labels },
    yAxis: { type: 'category', data: labels },
    visualMap: { min: -1, max: 1, show: false, inRange: { color: ['#ef4444', '#1f2937', '#10b981'] } },
    series: [{ type: 'heatmap', data }],
  };
  return <EChartBase option={option} width={width} height={height} />;
};
