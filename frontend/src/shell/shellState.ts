import type { MfeId } from './mfeRegistry';
import type { TerminalDensity, TerminalTheme } from '../design-system';

export type Fdc3Channel = 'red' | 'green' | 'blue' | 'amber' | 'none';
export type LayoutMode = '2x2' | '1x2' | '1x1';

export interface PanelTab {
  id: string;
  mfeId: MfeId;
  title: string;
  contextTicker: string;
}

export interface ShellPanel {
  id: string;
  fdc3Channel: Fdc3Channel;
  tabs: PanelTab[];
  activeTabId: string;
}

export interface ClosedTabEntry {
  panelId: string;
  tab: PanelTab;
}

export interface ShellState {
  layoutMode: LayoutMode;
  theme: TerminalTheme;
  density: TerminalDensity;
  activePanelId: string;
  panels: ShellPanel[];
  closedTabs: ClosedTabEntry[];
  launchpadOpen: boolean;
  appLauncherOpen: boolean;
  mfaVerified: boolean;
  oidcUser: string;
  commandHistory: string[];
}

export function createInitialShellState(): ShellState {
  return {
    layoutMode: '2x2',
    theme: 'obsidian',
    density: 'compact',
    activePanelId: 'panel-1',
    panels: [
      {
        id: 'panel-1',
        fdc3Channel: 'red',
        activeTabId: 'tab-overview',
        tabs: [
          { id: 'tab-overview', mfeId: 'OVERVIEW', title: 'OVERVIEW · TERMINAL', contextTicker: 'OVERVIEW' },
          { id: 'tab-1', mfeId: 'RISK', title: 'RISK · NVDA', contextTicker: 'NVDA' },
        ],
      },
      {
        id: 'panel-2',
        fdc3Channel: 'red',
        activeTabId: 'tab-2',
        tabs: [{ id: 'tab-2', mfeId: 'PORT', title: 'PORT · NVDA', contextTicker: 'NVDA' }],
      },
      {
        id: 'panel-3',
        fdc3Channel: 'green',
        activeTabId: 'tab-3',
        tabs: [{ id: 'tab-3', mfeId: 'ORDER', title: 'ORDER · AAPL', contextTicker: 'AAPL' }],
      },
      {
        id: 'panel-4',
        fdc3Channel: 'blue',
        activeTabId: 'tab-4',
        tabs: [{ id: 'tab-4', mfeId: 'BOOK', title: 'BOOK · MSFT', contextTicker: 'MSFT' }],
      },
    ],
    closedTabs: [],
    launchpadOpen: false,
    appLauncherOpen: false,
    mfaVerified: false,
    oidcUser: 'trader@finops.internal',
    commandHistory: ['NVDA RISK', 'AAPL ORDER', 'MSFT BOOK'],
  };
}

export function broadcastFdc3Context(
  panels: ShellPanel[],
  sourceChannel: Fdc3Channel,
  ticker: string
): ShellPanel[] {
  if (sourceChannel === 'none') return panels;
  return panels.map((panel) => {
    if (panel.fdc3Channel !== sourceChannel) return panel;
    return {
      ...panel,
      tabs: panel.tabs.map((tab) =>
        tab.id === panel.activeTabId
          ? { ...tab, contextTicker: ticker, title: `${tab.mfeId} · ${ticker}` }
          : tab
      ),
    };
  });
}

export function openTabInPanel(
  panels: ShellPanel[],
  panelId: string,
  mfeId: MfeId,
  ticker: string
): ShellPanel[] {
  const newTabId = `tab-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`;
  const newTab: PanelTab = {
    id: newTabId,
    mfeId,
    title: `${mfeId} · ${ticker}`,
    contextTicker: ticker,
  };
  return panels.map((p) =>
    p.id === panelId
      ? { ...p, tabs: [...p.tabs, newTab], activeTabId: newTabId }
      : p
  );
}

export function closeActiveTabInPanel(
  panels: ShellPanel[],
  panelId: string,
  closedTabs: ClosedTabEntry[]
): { panels: ShellPanel[]; closedTabs: ClosedTabEntry[] } {
  const target = panels.find((p) => p.id === panelId);
  if (!target || target.tabs.length <= 1) {
    return { panels, closedTabs };
  }
  const idx = target.tabs.findIndex((t) => t.id === target.activeTabId);
  const removed = target.tabs[idx];
  const remaining = target.tabs.filter((t) => t.id !== target.activeTabId);
  const nextActive = remaining[Math.max(0, idx - 1)].id;

  return {
    panels: panels.map((p) =>
      p.id === panelId ? { ...p, tabs: remaining, activeTabId: nextActive } : p
    ),
    closedTabs: [{ panelId, tab: removed }, ...closedTabs].slice(0, 20),
  };
}

export function reopenLastClosedTab(
  panels: ShellPanel[],
  closedTabs: ClosedTabEntry[]
): { panels: ShellPanel[]; closedTabs: ClosedTabEntry[] } {
  if (closedTabs.length === 0) return { panels, closedTabs };
  const [latest, ...rest] = closedTabs;
  return {
    panels: panels.map((p) =>
      p.id === latest.panelId
        ? { ...p, tabs: [...p.tabs, latest.tab], activeTabId: latest.tab.id }
        : p
    ),
    closedTabs: rest,
  };
}
