/**
 * Client-side statistical & quantitative math helpers for charting.
 */

export interface HistogramBin {
  x0: number;
  x1: number;
  count: number;
  density: number;
}

export interface BoxPlotStats {
  min: number;
  q1: number;
  median: number;
  q3: number;
  max: number;
  outliers: number[];
}

/** Compute sorted copy of numeric array, filtering non-finite values. */
export function cleanSorted(values: number[]): number[] {
  return values.filter(Number.isFinite).sort((a, b) => a - b);
}

/** Linear-interpolated quantile for a sorted array (p in [0, 1]). */
export function quantile(sorted: number[], p: number): number {
  if (sorted.length === 0) return 0;
  if (p <= 0) return sorted[0];
  if (p >= 1) return sorted[sorted.length - 1];
  const idx = (sorted.length - 1) * p;
  const lo = Math.floor(idx);
  const hi = Math.ceil(idx);
  return sorted[lo] + (sorted[hi] - sorted[lo]) * (idx - lo);
}

/** Compute histogram bins with both raw counts and probability density. */
export function computeHistogram(values: number[], binCount = 20): HistogramBin[] {
  const sorted = cleanSorted(values);
  if (sorted.length === 0) return [];
  const min = sorted[0];
  const max = sorted[sorted.length - 1];
  const span = max - min || 1;
  const step = span / binCount;

  const bins: HistogramBin[] = Array.from({ length: binCount }, (_, i) => ({
    x0: min + i * step,
    x1: min + (i + 1) * step,
    count: 0,
    density: 0,
  }));

  for (const v of sorted) {
    const idx = Math.min(binCount - 1, Math.max(0, Math.floor((v - min) / step)));
    bins[idx].count += 1;
  }

  const total = sorted.length;
  for (const b of bins) {
    b.density = b.count / (total * step);
  }
  return bins;
}

/** Gaussian Kernel Density Estimation (KDE) evaluated at `points` grid values. */
export function computeKDE(values: number[], points = 64): Array<{ x: number; y: number }> {
  const sorted = cleanSorted(values);
  const n = sorted.length;
  if (n === 0) return [];

  const mean = sorted.reduce((s, v) => s + v, 0) / n;
  const std = Math.sqrt(sorted.reduce((s, v) => s + (v - mean) ** 2, 0) / n) || 1;
  // Silverman's rule of thumb bandwidth
  const bw = 1.06 * std * Math.pow(n, -0.2);

  const min = sorted[0] - 2 * bw;
  const max = sorted[n - 1] + 2 * bw;
  const step = (max - min) / Math.max(points - 1, 1);
  const invSqrt2Pi = 1 / Math.sqrt(2 * Math.PI);

  return Array.from({ length: points }, (_, i) => {
    const x = min + i * step;
    let sum = 0;
    for (let j = 0; j < n; j++) {
      const z = (x - sorted[j]) / bw;
      sum += Math.exp(-0.5 * z * z) * invSqrt2Pi;
    }
    return { x, y: sum / (n * bw) };
  });
}

/** Compute Box & Whisker statistics (1.5 * IQR fences). */
export function computeBoxPlot(values: number[]): BoxPlotStats {
  const sorted = cleanSorted(values);
  if (sorted.length === 0) {
    return { min: 0, q1: 0, median: 0, q3: 0, max: 0, outliers: [] };
  }
  const q1 = quantile(sorted, 0.25);
  const median = quantile(sorted, 0.5);
  const q3 = quantile(sorted, 0.75);
  const iqr = q3 - q1;
  const loFence = q1 - 1.5 * iqr;
  const hiFence = q3 + 1.5 * iqr;

  const inliers = sorted.filter((v) => v >= loFence && v <= hiFence);
  const outliers = sorted.filter((v) => v < loFence || v > hiFence);

  return {
    min: inliers[0] ?? sorted[0],
    q1,
    median,
    q3,
    max: inliers[inliers.length - 1] ?? sorted[sorted.length - 1],
    outliers,
  };
}

/** Compute underwater drawdown series (in fractional terms, <= 0) from equity curve. */
export function computeDrawdown(equity: number[]): number[] {
  let peak = -Infinity;
  return equity.map((v) => {
    if (v > peak) peak = v;
    return peak > 0 ? (v - peak) / peak : 0;
  });
}

/** Compute rolling Sharpe ratio over a given window (annualized by `periodsPerYear`). */
export function computeRollingSharpe(
  returns: number[],
  window = 20,
  periodsPerYear = 252
): Array<number | null> {
  return returns.map((_, i) => {
    if (i + 1 < window) return null;
    const slice = returns.slice(i + 1 - window, i + 1);
    const mean = slice.reduce((s, v) => s + v, 0) / window;
    const variance = slice.reduce((s, v) => s + (v - mean) ** 2, 0) / window;
    const std = Math.sqrt(variance);
    if (std === 0) return 0;
    return (mean / std) * Math.sqrt(periodsPerYear);
  });
}
