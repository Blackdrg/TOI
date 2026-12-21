import React, { useEffect, useRef } from 'react';
import {
  createChart,
  CandlestickSeries,
  BarSeries,
  HistogramSeries,
  type IChartApi,
  type Time,
} from 'lightweight-charts';

export interface OhlcBar {
  time: Time;
  open: number;
  high: number;
  low: number;
  close: number;
  volume?: number;
}

export type PriceChartMode = 'candlestick' | 'ohlc' | 'heikinAshi';

/** Convert standard OHLC bars into Heikin-Ashi smoothed bars. */
export function toHeikinAshi(bars: OhlcBar[]): OhlcBar[] {
  const result: OhlcBar[] = [];
  for (let i = 0; i < bars.length; i++) {
    const b = bars[i];
    const haClose = (b.open + b.high + b.low + b.close) / 4;
    const haOpen =
      i === 0 ? (b.open + b.close) / 2 : (result[i - 1].open + result[i - 1].close) / 2;
    result.push({
      time: b.time,
      open: haOpen,
      high: Math.max(b.high, haOpen, haClose),
      low: Math.min(b.low, haOpen, haClose),
      close: haClose,
      volume: b.volume,
    });
  }
  return result;
}

/**
 * High-performance 60fps Price Action chart (Candlestick, OHLC, Heikin-Ashi)
 * with optional Volume histogram overlay powered by TradingView Lightweight Charts.
 */
export const PriceActionChart: React.FC<{
  bars: OhlcBar[];
  mode?: PriceChartMode;
  showVolume?: boolean;
  width: number;
  height: number;
}> = ({ bars, mode = 'candlestick', showVolume = true, width, height }) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const chartRef = useRef<IChartApi | null>(null);

  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;

    const chart = createChart(el, {
      width,
      height,
      layout: { background: { color: 'transparent' }, textColor: '#9ca3af' },
      grid: {
        vertLines: { color: 'rgba(255,255,255,0.05)' },
        horzLines: { color: 'rgba(255,255,255,0.05)' },
      },
      timeScale: { borderColor: '#374151' },
      rightPriceScale: { borderColor: '#374151' },
    });
    chartRef.current = chart;

    const data = mode === 'heikinAshi' ? toHeikinAshi(bars) : bars;

    if (mode === 'ohlc') {
      const series = chart.addSeries(BarSeries, {
        upColor: '#10b981',
        downColor: '#ef4444',
      });
      series.setData(data);
    } else {
      const series = chart.addSeries(CandlestickSeries, {
        upColor: '#10b981',
        downColor: '#ef4444',
        borderVisible: false,
        wickUpColor: '#10b981',
        wickDownColor: '#ef4444',
      });
      series.setData(data);
    }

    if (showVolume && bars.some((b) => b.volume !== undefined)) {
      const volSeries = chart.addSeries(HistogramSeries, {
        priceFormat: { type: 'volume' },
        priceScaleId: '',
      });
      volSeries.priceScale().applyOptions({ scaleMargins: { top: 0.8, bottom: 0 } });
      volSeries.setData(
        bars.map((b) => ({
          time: b.time,
          value: b.volume ?? 0,
          color: b.close >= b.open ? 'rgba(16, 185, 129, 0.35)' : 'rgba(239, 68, 68, 0.35)',
        }))
      );
    }

    chart.timeScale().fitContent();

    return () => {
      chart.remove();
      chartRef.current = null;
    };
  }, [bars, mode, showVolume]);

  useEffect(() => {
    chartRef.current?.resize(width, height);
  }, [width, height]);

  return <div ref={containerRef} style={{ width, height }} />;
};
