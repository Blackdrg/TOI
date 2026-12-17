import { describe, expect, it } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import { parseCommand } from './commandParser';
import {
  broadcastFdc3Context,
  closeActiveTabInPanel,
  createInitialShellState,
  openTabInPanel,
  reopenLastClosedTab,
} from './shellState';
import { TerminalShellApp } from './TerminalShellApp';

describe('Stage 3: Shell & MFE', () => {
  it('parses <CONTEXT> <MNEMONIC> <PARAMS> grammar', () => {
    expect(parseCommand('NVDA RISK')).toEqual({
      raw: 'NVDA RISK',
      context: 'NVDA',
      mnemonic: 'RISK',
      params: [],
    });
    expect(parseCommand('LPAD')).toEqual({
      raw: 'LPAD',
      mnemonic: 'LPAD',
      params: [],
    });
    expect(parseCommand('THEME amber')).toEqual({
      raw: 'THEME amber',
      mnemonic: 'THEME',
      params: ['amber'],
    });
  });

  it('broadcasts FDC3 context only to panels on the same color channel', () => {
    const state = createInitialShellState();
    const updated = broadcastFdc3Context(state.panels, 'red', 'TSLA');
    expect(updated[0].tabs[0].contextTicker).toBe('TSLA');
    expect(updated[1].tabs[0].contextTicker).toBe('TSLA');
    expect(updated[2].tabs[0].contextTicker).toBe('AAPL'); // green channel unchanged
  });

  it('supports carousel tab open, close, and reopen', () => {
    const state = createInitialShellState();
    const withNew = openTabInPanel(state.panels, 'panel-1', 'AUDIT', 'NVDA');
    expect(withNew[0].tabs.length).toBe(2);

    const closed = closeActiveTabInPanel(withNew, 'panel-1', state.closedTabs);
    expect(closed.panels[0].tabs.length).toBe(1);
    expect(closed.closedTabs.length).toBe(1);

    const reopened = reopenLastClosedTab(closed.panels, closed.closedTabs);
    expect(reopened.panels[0].tabs.length).toBe(2);
    expect(reopened.closedTabs.length).toBe(0);
  });

  it('renders 4 panels and toggles Launchpad & App Launcher', () => {
    render(<TerminalShellApp />);
    expect(screen.getByTestId('shell-panel-panel-1')).toBeInTheDocument();
    expect(screen.getByTestId('shell-panel-panel-4')).toBeInTheDocument();

    fireEvent.click(screen.getByText('LPAD (Alt+0)'));
    expect(screen.getByTestId('launchpad-overlay')).toBeInTheDocument();

    fireEvent.click(screen.getByText('APPS (Alt+Space)'));
    expect(screen.getByTestId('app-launcher-overlay')).toBeInTheDocument();
  });
});
