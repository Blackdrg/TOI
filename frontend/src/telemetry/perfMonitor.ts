export interface LatencySample {
  metric: 'tick_to_render_ms' | 'cmd_dispatch_ms' | 'grid_scroll_ms';
  valueMs: number;
  timestampMs: number;
}

export interface BudgetSummary {
  count: number;
  p95Ms: number;
  maxMs: number;
  withinBudget: boolean;
  budgetMs: number;
}

export class PerfMonitor {
  private samples: LatencySample[] = [];
  private readonly maxSamples: number;

  constructor(maxSamples = 500) {
    this.maxSamples = maxSamples;
  }

  record(metric: LatencySample['metric'], valueMs: number): void {
    this.samples.push({ metric, valueMs, timestampMs: Date.now() });
    if (this.samples.length > this.maxSamples) {
      this.samples.shift();
    }
  }

  summarize(metric: LatencySample['metric'], budgetMs: number): BudgetSummary {
    const values = this.samples
      .filter((s) => s.metric === metric)
      .map((s) => s.valueMs)
      .sort((a, b) => a - b);

    if (values.length === 0) {
      return { count: 0, p95Ms: 0, maxMs: 0, withinBudget: true, budgetMs };
    }

    const p95Idx = Math.min(values.length - 1, Math.floor(values.length * 0.95));
    const p95Ms = values[p95Idx];
    const maxMs = values[values.length - 1];

    return {
      count: values.length,
      p95Ms,
      maxMs,
      withinBudget: p95Ms <= budgetMs,
      budgetMs,
    };
  }
}
