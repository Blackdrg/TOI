import React from 'react';
import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import tokens from './tokens.json';
import {
  COMPONENT_CATALOG,
  registerFinOpsWebComponents,
  // 1. Layout & Windowing (9)
  TerminalShell, PanelFrame, SplitPane, HairlineDivider, ToolbarStrip,
  StatusFooter, DrawerPane, ModalOverlay, BannerAlert,
  // 2. Navigation & Mnemonics (8)
  CommandInput, CarouselTabBar, BreadcrumbTrail, AppLauncherGrid,
  MnemonicBadge, Fdc3ChannelDot, ContextPill, ShortcutHint,
  // 3. Data Display & High-Density Grids (10)
  HighDensityGrid, ObliqueHeaderCell, TabularNumber, PriceTickCell,
  DeltaBadge, KeyValueRow, AuditHashBadge, StaleDataBadge, EmptyState, SkeletonRow,
  // 4. Inputs & Order Tickets (10)
  TerminalButton, TickerInput, NumericStepper, SideToggle, OrderTypeSelect,
  DensitySwitcher, ThemeSwitcher, SearchFilterInput, MfaCodeInput, ShockSlider,
  // 5. Charts & Financial Visualizations (8)
  SparklineChart, CandlestickMini, DepthBar, VarWaterfall,
  ExposureHeatmap, LatencyHistogram, DrawdownArea, RiskGauge,
  // 6. Feedback, Risk & Compliance Overlays (7)
  BreachBanner, KillSwitchBadge, ApprovalStatusChip, SimulationWaterMark,
  ToastNotice, ConfirmActionDialog, TooltipBox
} from './index';

describe('Stage 2 Design System: W3C Tokens, Web Components & 52+ Components', () => {
  it('defines W3C design tokens for 3 themes and 3 density scales', () => {
    expect(Object.keys(tokens.themes)).toEqual(['obsidian', 'slate', 'amber']);
    expect(Object.keys(tokens.density)).toEqual(['compact', 'standard', 'comfort']);
    expect(Object.keys(tokens.fdc3Channels)).toEqual(['red', 'blue', 'green', 'amber']);
  });

  it('exports 52 standardized tokenized components and registers Web Component primitives', () => {
    expect(COMPONENT_CATALOG.length).toBeGreaterThanOrEqual(52);
    registerFinOpsWebComponents();
    expect(customElements.get('fin-panel')).toBeDefined();
    expect(customElements.get('fin-tabular')).toBeDefined();
    expect(customElements.get('fin-badge')).toBeDefined();
  });

  it('renders all 52 tokenized components cleanly across themes', () => {
    const onCmd = vi.fn();
    const { container } = render(
      <TerminalShell theme="obsidian" density="compact">
        <BannerAlert tone="warn" message="Stage 2 Banner" />
        <ToolbarStrip>
          <CommandInput value="" onChange={() => {}} onSubmit={onCmd} />
          <ThemeSwitcher value="obsidian" onChange={() => {}} />
          <DensitySwitcher value="compact" onChange={() => {}} />
        </ToolbarStrip>
        <SplitPane direction="horizontal" left={
          <PanelFrame title="LEFT" focused>
            <CarouselTabBar
              tabs={[{ id: 't1', label: 'RISK' }, { id: 't2', label: 'EXEC' }]}
              activeId="t1"
              onSelect={() => {}}
              onClose={() => {}}
            />
            <BreadcrumbTrail items={['FIRM', 'BOOK-1', 'AAPL']} onSelect={() => {}} />
            <Fdc3ChannelDot channel="red" onClick={() => {}} />
            <ContextPill ticker="AAPL" channel="red" />
            <MnemonicBadge code="VAR" />
            <ShortcutHint keys="Alt+5" />
            <HairlineDivider />
            <KeyValueRow label="99% VaR" value="$1,420,500" />
            <TabularNumber value={1234.56} decimals={2} />
            <PriceTickCell price={228.45} direction="up" />
            <DeltaBadge delta={1.25} />
            <AuditHashBadge hash="8f9a2c1d" verified />
            <StaleDataBadge gapCount={2} />
            <ObliqueHeaderCell label="CHG%" />
            <EmptyState message="No breaks" />
            <SkeletonRow columns={4} />
          </PanelFrame>
        } right={
          <PanelFrame title="RIGHT">
            <AppLauncherGrid items={[{ id: 'a1', label: 'RISK', shortcut: 'Alt+5' }]} onLaunch={() => {}} />
            <TerminalButton label="SUBMIT" onClick={() => {}} />
            <TickerInput value="MSFT" onChange={() => {}} />
            <NumericStepper value={100} onChange={() => {}} />
            <SideToggle value="BUY" onChange={() => {}} />
            <OrderTypeSelect value="LIMIT" onChange={() => {}} />
            <SearchFilterInput value="" onChange={() => {}} />
            <MfaCodeInput value="123456" onChange={() => {}} />
            <ShockSlider label="Spot Shock %" value={-5} min={-20} max={20} onChange={() => {}} />
            <SparklineChart values={[10, 12, 11, 14, 15]} />
            <CandlestickMini open={100} high={105} low={98} close={104} />
            <DepthBar bidSize={400} askSize={250} />
            <VarWaterfall items={[{ label: 'EQ', value: 800 }, { label: 'FX', value: 200 }]} />
            <ExposureHeatmap cells={[{ label: 'AAPL', weight: 0.8 }]} />
            <LatencyHistogram buckets={[12, 45, 18, 4]} />
            <DrawdownArea values={[0, -1.2, -2.5, -0.8]} />
            <RiskGauge value={72} limit={100} />
            <BreachBanner metric="VaR" value="$1.6M" limit="$1.5M" />
            <KillSwitchBadge active={false} />
            <ApprovalStatusChip status="PENDING" />
            <SimulationWaterMark active />
            <ToastNotice tone="ok" message="Synced" />
            <TooltipBox tip="Marginal VaR"><span>?</span></TooltipBox>
          </PanelFrame>
        } />
        <DrawerPane open={false} title="Copilot"><div>Body</div></DrawerPane>
        <ModalOverlay open={false} title="Modal"><div>Body</div></ModalOverlay>
        <ConfirmActionDialog open={false} title="Confirm" onConfirm={() => {}} onCancel={() => {}} />
        <StatusFooter left="SYSTEM OF RECORD: JAVA" right="STREAM: LIVE" />
      </TerminalShell>
    );
    expect(container.querySelector('[data-theme="obsidian"]')).not.toBeNull();
    expect(screen.getByText('99% VaR')).toBeInTheDocument();
  });

  it('virtualizes 100,000 rows in HighDensityGrid with oblique headers and keyboard navigation', () => {
    const rows = Array.from({ length: 100_000 }, (_, i) => ({
      id: `R-${i}`,
      sym: `SYM${i}`,
      px: 100 + (i % 50) * 0.25,
      chg: (i % 2 === 0 ? 1 : -1) * 0.42
    }));
    const onRowSelect = vi.fn();
    const { container } = render(
      <HighDensityGrid
        rows={rows}
        rowHeight={20}
        viewportHeight={200}
        obliqueHeaders
        columns={[
          { key: 'sym', label: 'SYM' },
          { key: 'px', label: 'LAST', numeric: true },
          { key: 'chg', label: 'CHG%', numeric: true }
        ]}
        onRowSelect={onRowSelect}
      />
    );
    const renderedRows = container.querySelectorAll('tbody tr');
    expect(renderedRows.length).toBeLessThan(30);
    expect(container.querySelectorAll('.fin-oblique-header').length).toBeGreaterThan(0);

    const gridEl = screen.getByRole('grid');
    fireEvent.keyDown(gridEl, { key: 'ArrowDown' });
    fireEvent.keyDown(gridEl, { key: 'Enter' });
    expect(onRowSelect).toHaveBeenCalledWith(rows[1]);
  });
});
