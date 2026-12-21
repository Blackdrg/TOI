import React from 'react';
import Plot from 'react-plotly.js';
import type * as echarts from 'echarts';
import { EChartBase } from './EChartBase';

/**
 * 3D Implied Volatility Surface (WebGL topological mesh).
 * Plots Strike (X), Time to Expiration (Y), and Implied Volatility (Z).
 */
export const ImpliedVolatilitySurface3D: React.FC<{
  strikes: number[];
  expiries: number[];
  /** 2D matrix [expiryIndex][strikeIndex] of implied volatilities */
  ivMatrix: number[][];
  width: number;
  height: number;
}> = ({ strikes, expiries, ivMatrix, width, height }) => {
  return (
    <Plot
      data={[
        {
          type: 'surface',
          x: strikes,
          y: expiries,
          z: ivMatrix,
          colorscale: 'Viridis',
        },
      ]}
      layout={{
        width,
        height,
        margin: { l: 0, r: 0, t: 10, b: 0 },
        paper_bgcolor: 'transparent',
        font: { color: '#9ca3af', size: 10 },
        scene: {
          xaxis: { title: { text: 'Strike' } },
          yaxis: { title: { text: 'Expiry (Yrs)' } },
          zaxis: { title: { text: 'IV' } },
        },
      }}
      config={{ displayModeBar: false, responsive: true }}
    />
  );
};

/** 2D Volatility Term Structure Curve (slice of the IV surface across expirations). */
export const VolatilityTermStructureChart: React.FC<{
  expiries: string[];
  ivs: number[];
  width: number;
  height: number;
}> = ({ expiries, ivs, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: expiries, name: 'Expiry' },
    yAxis: { type: 'value', scale: true, name: 'IV (%)' },
    series: [{ type: 'line', smooth: true, data: ivs, itemStyle: { color: '#818cf8' } }],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Greeks Sensitivity Curves (Delta, Gamma, Vega, Theta) across underlying price. */
export const GreeksSensitivityChart: React.FC<{
  spots: number[];
  series: Array<{ name: 'Delta' | 'Gamma' | 'Vega' | 'Theta'; data: number[] }>;
  width: number;
  height: number;
}> = ({ spots, series, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    legend: { top: 4 },
    grid: { left: 48, right: 20, top: 36, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: spots, name: 'Spot' },
    yAxis: { type: 'value', scale: true },
    series: series.map((s) => ({
      name: s.name,
      type: 'line',
      smooth: true,
      showSymbol: false,
      data: s.data,
    })),
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Stochastic Process / Monte Carlo Spaghetti Plot. */
export const SpaghettiMonteCarloChart: React.FC<{
  steps: string[];
  paths: number[][];
  width: number;
  height: number;
}> = ({ steps, paths, width, height }) => {
  const option: echarts.EChartsOption = {
    grid: { left: 48, right: 20, top: 20, bottom: 28, containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: steps },
    yAxis: { type: 'value', scale: true },
    series: paths.map((p, idx) => ({
      name: `Path ${idx + 1}`,
      type: 'line',
      showSymbol: false,
      lineStyle: { width: 1, opacity: 0.35 },
      data: p,
    })),
  };
  return <EChartBase option={option} width={width} height={height} />;
};
