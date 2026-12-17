import { describe, expect, it } from 'vitest';
import { PerfMonitor } from './perfMonitor';

describe('Stage 6: Telemetry & Performance Budgets', () => {
  it('computes p95 latency and verifies performance budget compliance', () => {
    const monitor = new PerfMonitor();
    for (let i = 1; i <= 20; i++) {
      monitor.record('tick_to_render_ms', i <= 19 ? 4.2 : 12.0);
    }

    const summary = monitor.summarize('tick_to_render_ms', 16.0);
    expect(summary.count).toBe(20);
    expect(summary.p95Ms).toBe(12.0);
    expect(summary.withinBudget).toBe(true);

    const strict = monitor.summarize('tick_to_render_ms', 8.0);
    expect(strict.withinBudget).toBe(false);
  });
});
