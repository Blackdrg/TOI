import React, { useEffect, useRef } from 'react';
import * as echarts from 'echarts';

export interface EChartBaseProps {
  option: echarts.EChartsOption;
  width: number;
  height: number;
  theme?: string | object;
}

/**
 * Lightweight React wrapper around Apache ECharts.
 * Designed to be rendered inside <ChartCard /> which provides measured width/height.
 */
export const EChartBase: React.FC<EChartBaseProps> = ({
  option,
  width,
  height,
  theme = 'dark',
}) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const instanceRef = useRef<echarts.ECharts | null>(null);

  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;

    const chart = echarts.init(el, theme, { renderer: 'canvas' });
    instanceRef.current = chart;

    return () => {
      chart.dispose();
      instanceRef.current = null;
    };
  }, [theme]);

  useEffect(() => {
    const chart = instanceRef.current;
    if (!chart) return;
    chart.setOption({ backgroundColor: 'transparent', ...option }, true);
  }, [option]);

  useEffect(() => {
    instanceRef.current?.resize({ width, height });
  }, [width, height]);

  return <div ref={containerRef} style={{ width, height }} />;
};
