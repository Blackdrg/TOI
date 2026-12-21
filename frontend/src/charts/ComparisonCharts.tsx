import React from 'react';
import type * as echarts from 'echarts';
import { EChartBase } from './EChartBase';

export type BarVariant =
  | 'vertical'
  | 'horizontal'
  | 'grouped'
  | 'stacked'
  | 'stacked100'
  | 'divergent';

export interface BarSeriesInput {
  name: string;
  data: number[];
  color?: string;
}

export interface BarChartProps {
  categories: string[];
  series: BarSeriesInput[];
  variant?: BarVariant;
  width: number;
  height: number;
}

/**
 * Unified Bar & Column chart supporting vertical, horizontal, grouped,
 * stacked, 100% stacked, and divergent variants.
 */
export const BarChart: React.FC<BarChartProps> = ({
  categories,
  series,
  variant = 'vertical',
  width,
  height,
}) => {
  const isHorizontal = variant === 'horizontal' || variant === 'divergent';
  const isStacked = variant === 'stacked' || variant === 'stacked100' || variant === 'divergent';

  const normalizedSeries: echarts.SeriesOption[] = series.map((s) => {
    let data = s.data;
    if (variant === 'stacked100') {
      data = s.data.map((val, idx) => {
        const total = series.reduce((sum, item) => sum + Math.abs(item.data[idx] ?? 0), 0) || 1;
        return Number(((val / total) * 100).toFixed(2));
      });
    }
    return {
      name: s.name,
      type: 'bar',
      stack: isStacked ? 'total' : undefined,
      data,
      itemStyle: s.color ? { color: s.color } : undefined,
    };
  });

  const categoryAxis: echarts.XAXisComponentOption | echarts.YAXisComponentOption = {
    type: 'category',
    data: categories,
  };
  const valueAxis: echarts.XAXisComponentOption | echarts.YAXisComponentOption = {
    type: 'value',
    max: variant === 'stacked100' ? 100 : undefined,
    axisLabel: variant === 'stacked100' ? { formatter: '{value}%' } : undefined,
  };

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    legend: { top: 4 },
    grid: { left: 48, right: 20, top: 36, bottom: 28, containLabel: true },
    xAxis: (isHorizontal ? valueAxis : categoryAxis) as echarts.XAXisComponentOption,
    yAxis: (isHorizontal ? categoryAxis : valueAxis) as echarts.YAXisComponentOption,
    series: normalizedSeries,
  };

  return <EChartBase option={option} width={width} height={height} />;
};


export interface WaterfallItem {
  label: string;
  value: number;
  isTotal?: boolean;
}

/** Waterfall chart for P&L attribution and variance analysis. */
export const WaterfallChart: React.FC<{
  items: WaterfallItem[];
  width: number;
  height: number;
}> = ({ items, width, height }) => {
  let running = 0;
  const base: number[] = [];
  const positive: (number | '-')[] = [];
  const negative: (number | '-')[] = [];

  for (const item of items) {
    if (item.isTotal) {
      base.push(0);
      positive.push(item.value >= 0 ? item.value : '-');
      negative.push(item.value < 0 ? Math.abs(item.value) : '-');
      running = item.value;
    } else if (item.value >= 0) {
      base.push(running);
      positive.push(item.value);
      negative.push('-');
      running += item.value;
    } else {
      running += item.value;
      base.push(running);
      positive.push('-');
      negative.push(Math.abs(item.value));
    }
  }

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 48, right: 20, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: items.map((i) => i.label) },
    yAxis: { type: 'value' },
    series: [
      {
        name: 'Base',
        type: 'bar',
        stack: 'wf',
        itemStyle: { borderColor: 'transparent', color: 'transparent' },
        emphasis: { itemStyle: { borderColor: 'transparent', color: 'transparent' } },
        data: base,
      },
      { name: 'Gain', type: 'bar', stack: 'wf', itemStyle: { color: '#10b981' }, data: positive },
      { name: 'Loss', type: 'bar', stack: 'wf', itemStyle: { color: '#ef4444' }, data: negative },
    ],
  };

  return <EChartBase option={option} width={width} height={height} />;
};


/** Lollipop chart for ranked factor weights or feature importance. */
export const LollipopChart: React.FC<{
  items: Array<{ label: string; value: number }>;
  width: number;
  height: number;
}> = ({ items, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 20, top: 20, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: items.map((i) => i.label) },
    yAxis: { type: 'value' },
    series: [
      {
        type: 'bar',
        barWidth: 2,
        itemStyle: { color: '#6366f1' },
        data: items.map((i) => i.value),
      },
      {
        type: 'scatter',
        symbolSize: 10,
        itemStyle: { color: '#818cf8' },
        data: items.map((i) => i.value),
      },
    ],
  };

  return <EChartBase option={option} width={width} height={height} />;
};


/** Pareto chart combining sorted bars with a cumulative percentage line. */
export const ParetoChart: React.FC<{
  items: Array<{ label: string; value: number }>;
  width: number;
  height: number;
}> = ({ items, width, height }) => {
  const sorted = [...items].sort((a, b) => b.value - a.value);
  const total = sorted.reduce((s, i) => s + i.value, 0) || 1;
  let cum = 0;
  const cumPct = sorted.map((i) => {
    cum += i.value;
    return Number(((cum / total) * 100).toFixed(1));
  });

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 48, top: 24, bottom: 28, containLabel: true },
    xAxis: { type: 'category', data: sorted.map((i) => i.label) },
    yAxis: [
      { type: 'value', name: 'Value' },
      { type: 'value', name: 'Cum %', min: 0, max: 100, axisLabel: { formatter: '{value}%' } },
    ],
    series: [
      { name: 'Value', type: 'bar', data: sorted.map((i) => i.value) },
      { name: 'Cumulative %', type: 'line', yAxisIndex: 1, smooth: true, data: cumPct },
    ],
  };

  return <EChartBase option={option} width={width} height={height} />;
};

