import React from 'react';
import type * as echarts from 'echarts';
import { EChartBase } from './EChartBase';

/** Scatter & Bubble chart (x, y, optional size & label). */
export const ScatterBubbleChart: React.FC<{
  points: Array<{ x: number; y: number; size?: number; label?: string }>;
  xName?: string;
  yName?: string;
  width: number;
  height: number;
}> = ({ points, xName = 'X', yName = 'Y', width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: {
      trigger: 'item',
      formatter: (p: unknown) => {
        const item = p as { data: [number, number, number, string] };
        const [x, y, s, label] = item.data;
        return `${label ? `<b>${label}</b><br/>` : ''}${xName}: ${x}<br/>${yName}: ${y}${s ? `<br/>Size: ${s}` : ''}`;
      },
    },
    grid: { left: 48, right: 20, top: 24, bottom: 32, containLabel: true },
    xAxis: { type: 'value', name: xName, scale: true },
    yAxis: { type: 'value', name: yName, scale: true },
    series: [
      {
        type: 'scatter',
        symbolSize: (val: number[]) => (val[2] ? Math.max(8, Math.min(40, val[2])) : 10),
        data: points.map((p) => [p.x, p.y, p.size ?? 10, p.label ?? '']),
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};


/** N×N Correlation Heatmap with diverging [-1, 1] color scale. */
export const CorrelationHeatmap: React.FC<{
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
    grid: { left: 64, right: 20, top: 16, bottom: 48, containLabel: true },
    xAxis: { type: 'category', data: labels, splitArea: { show: true } },
    yAxis: { type: 'category', data: labels, splitArea: { show: true } },
    visualMap: {
      min: -1,
      max: 1,
      calculable: true,
      orient: 'horizontal',
      left: 'center',
      bottom: 0,
      inRange: { color: ['#ef4444', '#1f2937', '#10b981'] },
    },
    series: [
      {
        type: 'heatmap',
        data,
        label: { show: labels.length <= 8 },
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};


/** Order Book Depth Chart (cumulative bid/ask step area). */
export const OrderBookDepthChart: React.FC<{
  bids: Array<{ price: number; cumulativeSize: number }>;
  asks: Array<{ price: number; cumulativeSize: number }>;
  width: number;
  height: number;
}> = ({ bids, asks, width, height }) => {
  const sortedBids = [...bids].sort((a, b) => a.price - b.price);
  const sortedAsks = [...asks].sort((a, b) => a.price - b.price);

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'value', scale: true, name: 'Price' },
    yAxis: { type: 'value', name: 'Cum. Size' },
    series: [
      {
        name: 'Bids',
        type: 'line',
        step: 'end',
        showSymbol: false,
        itemStyle: { color: '#10b981' },
        areaStyle: { color: 'rgba(16, 185, 129, 0.25)' },
        data: sortedBids.map((b) => [b.price, b.cumulativeSize]),
      },
      {
        name: 'Asks',
        type: 'line',
        step: 'start',
        showSymbol: false,
        itemStyle: { color: '#ef4444' },
        areaStyle: { color: 'rgba(239, 68, 68, 0.25)' },
        data: sortedAsks.map((a) => [a.price, a.cumulativeSize]),
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};


/** Radial Gauge for margin utilization, risk limits, or KPI targets. */
export const RadialGaugeChart: React.FC<{
  value: number;
  max?: number;
  label?: string;
  width: number;
  height: number;
}> = ({ value, max = 100, label = 'Utilization', width, height }) => {
  const option: echarts.EChartsOption = {
    series: [
      {
        type: 'gauge',
        max,
        progress: { show: true, width: 12 },
        axisLine: { lineStyle: { width: 12 } },
        detail: { valueAnimation: true, formatter: '{value}%', fontSize: 16 },
        data: [{ value, name: label }],
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

