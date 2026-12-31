import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, act } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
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
    const initialCount = state.panels[0].tabs.length;
    const withNew = openTabInPanel(state.panels, 'panel-1', 'AUDIT', 'NVDA');
    expect(withNew[0].tabs.length).toBe(initialCount + 1);

    const closed = closeActiveTabInPanel(withNew, 'panel-1', state.closedTabs);
    expect(closed.panels[0].tabs.length).toBe(initialCount);
    expect(closed.closedTabs.length).toBe(1);

    const reopened = reopenLastClosedTab(closed.panels, closed.closedTabs);
    expect(reopened.panels[0].tabs.length).toBe(initialCount + 1);
    expect(reopened.closedTabs.length).toBe(0);
  });

  it('renders 4 panels and toggles Launchpad & App Launcher', () => {
    render(
      <MemoryRouter>
        <TerminalShellApp
          initialAuthUser={{ username: 'test-user', roles: ['TRADER'], tenantId: 'TENANT-1', mfaEnrolled: false, token: 'test-token' }}
        />
      </MemoryRouter>
    );
    expect(screen.getByTestId('shell-panel-panel-1')).toBeInTheDocument();

    fireEvent.click(screen.getByText('LPAD (Alt+0)'));
    expect(screen.getByTestId('launchpad-overlay')).toBeInTheDocument();

    fireEvent.click(screen.getByText('APPS (Alt+Space)'));
    expect(screen.getByTestId('app-launcher-overlay')).toBeInTheDocument();
  });

  it('requires sign-in before rendering terminal, shows /auth/me in footer, and signs out cleanly', async () => {
    render(<MemoryRouter><TerminalShellApp /></MemoryRouter>);
    expect(screen.getByTestId('terminal-auth-gate')).toBeInTheDocument();
    expect(screen.queryByTestId('shell-panel-panel-1')).not.toBeInTheDocument();

    const fetchMock = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response(JSON.stringify({ message: 'Unauthorized' }), { status: 401 })
    );
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'trader1' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'wrong' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
    expect(await screen.findByRole('alert')).toBeInTheDocument();

    fetchMock.mockResolvedValueOnce(
      new Response(
        JSON.stringify({ token: 'test-token', expiresInSeconds: 900, username: 'trader1', roles: ['TRADER'], tenantId: 'TENANT-1', mfaEnrolled: true }),
        { status: 200, headers: { 'Content-Type': 'application/json' } }
      )
    );
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'correct' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));

    expect(await screen.findByTestId('shell-panel-panel-1')).toBeInTheDocument();
    expect(screen.getByText(/USER: trader1 · ROLES: TRADER · TENANT: TENANT-1 · MFA: ENROLLED/)).toBeInTheDocument();
    expect(screen.getByTestId('toi-sidebar')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Sign Out' }));
    expect(screen.getByTestId('terminal-auth-gate')).toBeInTheDocument();
    fetchMock.mockRestore();
  });

  it('locks session on 15-minute inactivity timeout', () => {
    vi.useFakeTimers();
    render(
      <MemoryRouter>
        <TerminalShellApp
          initialAuthUser={{ username: 'trader1', roles: ['TRADER'], tenantId: 'TENANT-1', mfaEnrolled: true, token: 'test-token' }}
        />
      </MemoryRouter>
    );
    expect(screen.getByTestId('shell-panel-panel-1')).toBeInTheDocument();
    act(() => {
      vi.advanceTimersByTime(15 * 60 * 1000 + 100);
    });
    expect(screen.getByTestId('terminal-auth-gate')).toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('Session locked due to inactivity.');
    vi.useRealTimers();
  });

  it('enforces forced password change and 6-digit MFA confirmation before terminal', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({ token: 'test-token', expiresInSeconds: 900, username: 'real_admin', roles: ['ADMIN'], tenantId: 'ALL', mfaEnrolled: true, passwordChangeRequired: true }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        )
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({ status: 'PASSWORD_CHANGED', passwordChangeRequired: false, mfaSecret: 'JBSWY3DPEHPK3PXP' }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        )
      )
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: 'Invalid MFA' }), { status: 403 }))
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ status: 'MFA_CONFIRMED', mfaSecretConfirmed: true }), { status: 200, headers: { 'Content-Type': 'application/json' } })
      );

    render(<MemoryRouter><TerminalShellApp /></MemoryRouter>);
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'real_admin' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'StrongAdmin!2026#' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));

    expect(await screen.findByTestId('terminal-password-change-gate')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('New Password'), { target: { value: 'NewStrongAdmin!2026#' } });
    fireEvent.click(screen.getByRole('button', { name: 'Update Password' }));

    expect(await screen.findByTestId('once-mfa-secret')).toHaveTextContent('JBSWY3DPEHPK3PXP');
    fireEvent.change(screen.getByLabelText('Confirm MFA Code'), { target: { value: '000000' } });
    fireEvent.click(screen.getByRole('button', { name: /Confirm MFA/i }));
    expect(await screen.findByRole('alert')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Confirm MFA Code'), { target: { value: '123456' } });
    fireEvent.click(screen.getByRole('button', { name: /Confirm MFA/i }));
    expect(await screen.findByTestId('shell-panel-panel-1')).toBeInTheDocument();
    fetchMock.mockRestore();
  });
});
