import React from 'react';
import type * as echarts from 'echarts';
import { EChartBase } from './EChartBase';

export type TimeSeriesVariant = 'line' | 'area' | 'stackedArea' | 'step';

export interface TimeSeriesInput {
  name: string;
  data: Array<number | null>;
  color?: string;
}

/**
 * Line, Multi-Line, Area, Stacked Area, and Step Line chart.
 */
export const TimeSeriesChart: React.FC<{
  timestamps: string[];
  series: TimeSeriesInput[];
  variant?: TimeSeriesVariant;
  width: number;
  height: number;
}> = ({ timestamps, series, variant = 'line', width, height }) => {
  const isArea = variant === 'area' || variant === 'stackedArea';
  const isStacked = variant === 'stackedArea';
  const isStep = variant === 'step';

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    legend: { top: 4 },
    grid: { left: 48, right: 20, top: 36, bottom: 28, containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: timestamps },
    yAxis: { type: 'value', scale: true },
    series: series.map((s) => ({
      name: s.name,
      type: 'line',
      stack: isStacked ? 'total' : undefined,
      step: isStep ? 'end' : false,
      areaStyle: isArea ? { opacity: 0.25 } : undefined,
      showSymbol: false,
      smooth: !isStep,
      itemStyle: s.color ? { color: s.color } : undefined,
      data: s.data,
    })),
  };

  return <EChartBase option={option} width={width} height={height} />;
};

/**
 * Fan chart displaying a median forecast/path with lower & upper confidence bands.
 */
export const FanChart: React.FC<{
  timestamps: string[];
  median: number[];
  lower: number[];
  upper: number[];
  width: number;
  height: number;
}> = ({ timestamps, median, lower, upper, width, height }) => {
  const bandSpread = upper.map((u, i) => u - (lower[i] ?? 0));

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: timestamps },
    yAxis: { type: 'value', scale: true },
    series: [
      {
        name: 'Lower',
        type: 'line',
        stack: 'fan',
        lineStyle: { opacity: 0 },
        showSymbol: false,
        data: lower,
      },
      {
        name: 'Confidence Band',
        type: 'line',
        stack: 'fan',
        lineStyle: { opacity: 0 },
        areaStyle: { color: 'rgba(99, 102, 241, 0.22)' },
        showSymbol: false,
        data: bandSpread,
      },
      {
        name: 'Median',
        type: 'line',
        showSymbol: false,
        lineStyle: { width: 2, color: '#818cf8' },
        data: median,
      },
    ],
  };

  return <EChartBase option={option} width={width} height={height} />;
};
