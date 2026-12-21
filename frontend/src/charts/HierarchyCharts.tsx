import React from 'react';
import type * as echarts from 'echarts';
import { EChartBase } from './EChartBase';

export interface HierarchyNode {
  name: string;
  value?: number;
  children?: HierarchyNode[];
}

/** Pie or Donut chart for part-to-whole allocation. */
export const PieDonutChart: React.FC<{
  data: Array<{ name: string; value: number }>;
  donut?: boolean;
  width: number;
  height: number;
}> = ({ data, donut = true, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    legend: { bottom: 4, type: 'scroll' },
    series: [
      {
        type: 'pie',
        radius: donut ? ['45%', '72%'] : '72%',
        center: ['50%', '46%'],
        label: { show: false },
        data,
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Sunburst chart for multi-level portfolio/sector hierarchy. */
export const SunburstChart: React.FC<{
  data: HierarchyNode[];
  width: number;
  height: number;
}> = ({ data, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'item' },
    series: [
      {
        type: 'sunburst',
        data,
        radius: ['15%', '88%'],
        label: { rotate: 'radial', fontSize: 10 },
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Treemap for nested market-cap or risk-weight allocation. */
export const TreemapChart: React.FC<{
  data: HierarchyNode[];
  width: number;
  height: number;
}> = ({ data, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'item' },
    series: [
      {
        type: 'treemap',
        data,
        roam: false,
        breadcrumb: { show: true },
        label: { show: true, formatter: '{b}' },
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};

/** Sankey diagram for capital flow, attribution, or order routing. */
export const SankeyChart: React.FC<{
  nodes: Array<{ name: string }>;
  links: Array<{ source: string; target: string; value: number }>;
  width: number;
  height: number;
}> = ({ nodes, links, width, height }) => {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'item', triggerOn: 'mousemove' },
    series: [
      {
        type: 'sankey',
        data: nodes,
        links,
        emphasis: { focus: 'adjacency' },
        lineStyle: { color: 'gradient', curveness: 0.5 },
      },
    ],
  };
  return <EChartBase option={option} width={width} height={height} />;
};
