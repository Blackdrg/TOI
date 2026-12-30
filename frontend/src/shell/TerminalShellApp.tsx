import React, { useCallback, useEffect, useRef, useState } from 'react';
import { FinOpsApiClient, type AuthMe } from '../api/client';
import {
  AppLauncherGrid,
  CarouselTabBar,
  CommandInput,
  DensitySwitcher,
  Fdc3ChannelDot,
  PanelFrame,
  StatusFooter,
  TerminalShell,
  ThemeSwitcher,
  ToolbarStrip,
} from '../design-system';
import { parseCommand } from './commandParser';
import { getMfeByMnemonic, MFE_REGISTRY, type MfeId } from './mfeRegistry';
import { MfeContent } from './MfeContent';
import { ToiSidebar } from './ToiSidebar';
import {
  broadcastFdc3Context,
  closeActiveTabInPanel,
  createInitialShellState,
  openTabInPanel,
  reopenLastClosedTab,
  type Fdc3Channel,
  type LayoutMode,
  type ShellState,
} from './shellState';
import './shell.css';

const FDC3_CHANNELS: Fdc3Channel[] = ['red', 'green', 'blue', 'amber', 'none'];

export interface TerminalShellAppProps {
  initialAuthUser?: AuthMe & { password?: string };
}

export const TerminalShellApp: React.FC<TerminalShellAppProps> = ({ initialAuthUser }) => {
  const [authUser, setAuthUser] = useState<(AuthMe & { password: string }) | null>(
    initialAuthUser ? { ...initialAuthUser, password: initialAuthUser.password ?? '' } : null
  );
  const [loginUser, setLoginUser] = useState('');
  const [loginPass, setLoginPass] = useState('');
  const [loginError, setLoginError] = useState<string | null>(null);
  const [newPassword, setNewPassword] = useState('');
  const [onceMfaSecret, setOnceMfaSecret] = useState<string | null>(null);
  const [mfaConfirmCode, setMfaConfirmCode] = useState('');
  const [state, setState] = useState<ShellState>(() => createInitialShellState());
  const [cmdValue, setCmdValue] = useState('');
  const cmdInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    if (!authUser) return;
    let timer = window.setTimeout(() => {
      setAuthUser(null);
      setLoginPass('');
      setLoginError('Session locked due to inactivity.');
    }, 15 * 60 * 1000);
    const reset = () => {
      window.clearTimeout(timer);
      timer = window.setTimeout(() => {
        setAuthUser(null);
        setLoginPass('');
        setLoginError('Session locked due to inactivity.');
      }, 15 * 60 * 1000);
    };
    window.addEventListener('keydown', reset);
    window.addEventListener('mousedown', reset);
    return () => {
      window.clearTimeout(timer);
      window.removeEventListener('keydown', reset);
      window.removeEventListener('mousedown', reset);
    };
  }, [authUser]);

  const handleSignIn = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!loginUser.trim() || !loginPass.trim()) {
      setLoginError('Username and password are required.');
      return;
    }
    setLoginError(null);
    try {
      const client = new FinOpsApiClient(loginUser.trim(), loginPass);
      const me = await client.getAuthMe();
      setAuthUser({ ...me, password: loginPass });
      setLoginPass('');
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Authentication failed.';
      if (msg.includes('429')) {
        setLoginError('Account temporarily locked due to too many failed attempts. Please wait before retrying.');
      } else if (msg.includes('401')) {
        setLoginError('Invalid username or password.');
      } else {
        setLoginError(msg);
      }
    }
  };

  const executeCommand = useCallback((raw: string) => {
    const parsed = parseCommand(raw);
    if (!parsed) return;

    setState((prev) => {
      const nextHistory = [parsed.raw, ...prev.commandHistory].slice(0, 50);

      if (parsed.mnemonic === 'LPAD') {
        return { ...prev, launchpadOpen: !prev.launchpadOpen, appLauncherOpen: false, commandHistory: nextHistory };
      }
      if (parsed.mnemonic === 'APPS') {
        return { ...prev, appLauncherOpen: !prev.appLauncherOpen, launchpadOpen: false, commandHistory: nextHistory };
      }
      if (parsed.mnemonic === 'THEME' && parsed.params[0]) {
        const t = parsed.params[0].toLowerCase();
        if (t === 'obsidian' || t === 'slate' || t === 'amber') {
          return { ...prev, theme: t, commandHistory: nextHistory };
        }
      }
      if (parsed.mnemonic === 'DENSITY' && parsed.params[0]) {
        const d = parsed.params[0].toLowerCase();
        if (d === 'compact' || d === 'standard' || d === 'comfort') {
          return { ...prev, density: d, commandHistory: nextHistory };
        }
      }
      if (parsed.mnemonic === 'LAYOUT' && parsed.params[0]) {
        const l = parsed.params[0].toLowerCase();
        if (l === '2x2' || l === '1x2' || l === '1x1') {
          return { ...prev, layoutMode: l as LayoutMode, commandHistory: nextHistory };
        }
      }

      const mfe = getMfeByMnemonic(parsed.mnemonic);
      if (mfe) {
        const activePanel = prev.panels.find((p) => p.id === prev.activePanelId) ?? prev.panels[0];
        const currentTab = activePanel.tabs.find((t) => t.id === activePanel.activeTabId);
        const ticker = parsed.context ?? currentTab?.contextTicker ?? 'NVDA';

        let updatedPanels = openTabInPanel(prev.panels, activePanel.id, mfe.id, ticker);
        if (parsed.context && activePanel.fdc3Channel !== 'none') {
          updatedPanels = broadcastFdc3Context(updatedPanels, activePanel.fdc3Channel, ticker);
        }
        return {
          ...prev,
          panels: updatedPanels,
          launchpadOpen: false,
          appLauncherOpen: false,
          commandHistory: nextHistory,
        };
      }

      return { ...prev, commandHistory: nextHistory };
    });
    setCmdValue('');
  }, []);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.ctrlKey && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        cmdInputRef.current?.focus();
      } else if (e.altKey && e.key === '0') {
        e.preventDefault();
        setState((prev) => ({ ...prev, launchpadOpen: !prev.launchpadOpen, appLauncherOpen: false }));
      } else if (e.altKey && e.code === 'Space') {
        e.preventDefault();
        setState((prev) => ({ ...prev, appLauncherOpen: !prev.appLauncherOpen, launchpadOpen: false }));
      } else if (e.ctrlKey && e.key.toLowerCase() === 'w') {
        e.preventDefault();
        setState((prev) => {
          const res = closeActiveTabInPanel(prev.panels, prev.activePanelId, prev.closedTabs);
          return { ...prev, panels: res.panels, closedTabs: res.closedTabs };
        });
      } else if (e.ctrlKey && e.shiftKey && e.key.toLowerCase() === 't') {
        e.preventDefault();
        setState((prev) => {
          const res = reopenLastClosedTab(prev.panels, prev.closedTabs);
          return { ...prev, panels: res.panels, closedTabs: res.closedTabs };
        });
      } else if (e.altKey && e.key >= '1' && e.key <= '6') {
        const idx = Number(e.key) - 1;
        const mfe = MFE_REGISTRY[idx];
        if (mfe) {
          e.preventDefault();
          executeCommand(mfe.mnemonic);
        }
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [executeCommand]);

  const visiblePanels =
    state.layoutMode === '1x1'
      ? state.panels.slice(0, 1)
      : state.layoutMode === '1x2'
        ? state.panels.slice(0, 2)
        : state.panels;

  if (!authUser) {
    return (
      <div className="fin-shell-root" data-theme={state.theme} data-density={state.density} data-testid="terminal-auth-gate">
        <form className="fin-login-card" onSubmit={handleSignIn} style={{ maxWidth: 360, margin: '10vh auto', padding: 24 }}>
          <h2>FINOPS TERMINAL · SIGN IN</h2>
          {loginError && <div role="alert" style={{ color: '#ef4444', marginBottom: 8 }}>{loginError}</div>}
          <input
            aria-label="Username"
            placeholder="Username"
            value={loginUser}
            onChange={(e) => setLoginUser(e.target.value)}
            style={{ display: 'block', width: '100%', marginBottom: 8, padding: 8 }}
          />
          <input
            aria-label="Password"
            placeholder="Password"
            type="password"
            value={loginPass}
            onChange={(e) => setLoginPass(e.target.value)}
            style={{ display: 'block', width: '100%', marginBottom: 12, padding: 8 }}
          />
          <button type="submit" style={{ padding: '8px 16px' }}>Sign In</button>
        </form>
      </div>
    );
  }

  if (authUser.passwordChangeRequired || onceMfaSecret) {
    return (
      <div className="fin-shell-root" data-theme={state.theme} data-density={state.density} data-testid="terminal-password-change-gate">
        <div className="fin-login-card" style={{ maxWidth: 420, margin: '10vh auto', padding: 24 }}>
          <h2>PASSWORD CHANGE &amp; MFA SETUP</h2>
          {loginError && <div role="alert" style={{ color: '#ef4444', marginBottom: 8 }}>{loginError}</div>}
          {onceMfaSecret ? (
            <form
              onSubmit={async (e) => {
                e.preventDefault();
                setLoginError(null);
                try {
                  const client = new FinOpsApiClient(authUser.username, authUser.password);
                  await client.confirmMfa(Number(mfaConfirmCode));
                  setOnceMfaSecret(null);
                  setMfaConfirmCode('');
                } catch (err) {
                  setLoginError(err instanceof Error ? err.message : 'Invalid MFA code.');
                }
              }}
            >
              <p>Save your one-time TOTP MFA secret (shown once only):</p>
              <code data-testid="once-mfa-secret" style={{ display: 'block', padding: 8, marginBottom: 12 }}>{onceMfaSecret}</code>
              <input
                aria-label="Confirm MFA Code"
                placeholder="6-digit TOTP code"
                value={mfaConfirmCode}
                onChange={(e) => setMfaConfirmCode(e.target.value)}
                style={{ display: 'block', width: '100%', marginBottom: 12, padding: 8 }}
              />
              <button type="submit" style={{ padding: '8px 16px' }}>Confirm MFA &amp; Continue</button>
            </form>
          ) : (
            <form
              onSubmit={async (e) => {
                e.preventDefault();
                setLoginError(null);
                try {
                  const client = new FinOpsApiClient(authUser.username, authUser.password);
                  const res = await client.changePassword(authUser.password, newPassword);
                  setAuthUser({ ...authUser, password: newPassword, passwordChangeRequired: false });
                  setNewPassword('');
                  if (res.mfaSecret) setOnceMfaSecret(res.mfaSecret);
                } catch (err) {
                  setLoginError(err instanceof Error ? err.message : 'Password change failed.');
                }
              }}
            >
              <input
                aria-label="New Password"
                placeholder="New Password (>= 12 chars)"
                type="password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                style={{ display: 'block', width: '100%', marginBottom: 12, padding: 8 }}
              />
              <button type="submit" style={{ padding: '8px 16px' }}>Update Password</button>
            </form>
          )}
        </div>
      </div>
    );
  }

  return (
    <div
      className="fin-shell-root"
      data-theme={state.theme}
      data-density={state.density}
      data-testid="terminal-shell-root"
    >
      <TerminalShell theme={state.theme} density={state.density}>
        <ToolbarStrip>
          <div className="fin-cmd-wrap">
            <CommandInput
              value={cmdValue}
              onChange={setCmdValue}
              onSubmit={() => executeCommand(cmdValue)}
              placeholder="Type <CONTEXT> <MNEMONIC> <GO> (e.g. NVDA RISK, LPAD, APPS) · Ctrl+K"
            />
          </div>
          <div className="fin-toolbar-actions">
            <button
              type="button"
              className="fin-btn"
              onClick={() => setState((p) => ({ ...p, launchpadOpen: !p.launchpadOpen, appLauncherOpen: false }))}
            >
              LPAD (Alt+0)
            </button>
            <button
              type="button"
              className="fin-btn"
              onClick={() => setState((p) => ({ ...p, appLauncherOpen: !p.appLauncherOpen, launchpadOpen: false }))}
            >
              APPS (Alt+Space)
            </button>
            <ThemeSwitcher
              value={state.theme}
              onChange={(theme) => setState((p) => ({ ...p, theme }))}
            />
            <DensitySwitcher
              value={state.density}
              onChange={(density) => setState((p) => ({ ...p, density }))}
            />
            <button
              type="button"
              className="fin-btn"
              onClick={() => {
                setAuthUser(null);
                setLoginPass('');
                setLoginError(null);
              }}
            >
              Sign Out
            </button>
          </div>
        </ToolbarStrip>
        <div className="fin-workspace-shell">
          <ToiSidebar
            onSelectItem={(item) => {
              setState((prev) => ({
                ...prev,
                panels: openTabInPanel(prev.panels, prev.activePanelId, item.mfeId, 'NVDA'),
              }));
            }}
          />
          <aside className="fin-left-rail" aria-label="Module Navigation">
            {(
              [
                ['OVERVIEW', 'Overview'],
                ['EXECUTION', 'Execution'],
                ['ORDER', 'Order Ticket'],
                ['BOOK', 'Order Book'],
                ['PORT', 'Portfolio'],
                ['LEDGER', 'Ledger'],
                ['RISK', 'Risk & VaR'],
                ['RECONCILIATION', 'Reconciliation'],
                ['SURVEILLANCE', 'Surveillance'],
                ['APPROVALS', 'Approvals'],
                ['DATAQUALITY', 'Data Quality'],
                ['AUDIT', 'Audit'],
                ['QUANT', 'Quant'],
              ] as const
            ).map(([mfe, label]) => (
              <button
                key={mfe}
                type="button"
                className={`fin-rail-btn ${state.panels.find((p) => p.id === state.activePanelId)?.tabs.find((t) => t.id === state.panels.find((p2) => p2.id === state.activePanelId)?.activeTabId)?.mfeId === mfe ? 'active' : ''}`}
                onClick={() => executeCommand(`OVERVIEW ${mfe}`)}
              >
                {label}
              </button>
            ))}
          </aside>
          <div className={`fin-panel-grid fin-layout-${state.layoutMode}`} data-testid="panel-grid" style={{ flex: 1 }}>
          {visiblePanels.map((panel) => {
            const activeTab = panel.tabs.find((t) => t.id === panel.activeTabId) ?? panel.tabs[0];
            const isActive = panel.id === state.activePanelId;
            return (
              <div
                key={panel.id}
                className={`fin-panel-slot ${isActive ? 'fin-panel-active' : ''}`}
                onClick={() => setState((p) => ({ ...p, activePanelId: panel.id }))}
                data-testid={`shell-panel-${panel.id}`}
              >
                <PanelFrame
                  title={activeTab.title}
                  focused={isActive}
                  rightSlot={
                    <div className="fin-panel-controls">
                      <button
                        type="button"
                        className="fin-fdc3-btn"
                        title={`FDC3 Channel: ${panel.fdc3Channel}`}
                        onClick={(e) => {
                          e.stopPropagation();
                          const next =
                            FDC3_CHANNELS[(FDC3_CHANNELS.indexOf(panel.fdc3Channel) + 1) % FDC3_CHANNELS.length];
                          setState((p) => ({
                            ...p,
                            panels: p.panels.map((pl) =>
                              pl.id === panel.id ? { ...pl, fdc3Channel: next } : pl
                            ),
                          }));
                        }}
                      >
                        {panel.fdc3Channel !== 'none' ? (
                          <span
                            aria-hidden="true"
                            style={{
                              display: 'inline-block',
                              width: 9,
                              height: 9,
                              borderRadius: '50%',
                              background: `var(--fin-fdc3-${panel.fdc3Channel})`,
                            }}
                          />
                        ) : (
                          <span>○</span>
                        )}
                      </button>
                    </div>
                  }
                >
                  <CarouselTabBar
                    tabs={panel.tabs.map((t) => ({ id: t.id, label: t.title }))}
                    activeId={panel.activeTabId}
                    onSelect={(tabId) =>
                      setState((p) => ({
                        ...p,
                        panels: p.panels.map((pl) =>
                          pl.id === panel.id ? { ...pl, activeTabId: tabId } : pl
                        ),
                      }))
                    }
                    onClose={() =>
                      setState((p) => {
                        const res = closeActiveTabInPanel(p.panels, panel.id, p.closedTabs);
                        return { ...p, panels: res.panels, closedTabs: res.closedTabs };
                      })
                    }
                  />
                  <MfeContent
                    mfeId={activeTab.mfeId as MfeId}
                    ticker={activeTab.contextTicker}
                    mfaVerified={state.mfaVerified}
                    onVerifyMfa={async (code: string) => {
                      const parsed = Number(code);
                      if (!Number.isInteger(parsed) || code.length !== 6) return;
                      const client = new FinOpsApiClient(authUser.username, authUser.password);
                      await client.confirmMfa(parsed);
                      setState((p) => ({ ...p, mfaVerified: true }));
                    }}
                    username={authUser.username}
                    password={authUser.password}
                  />
                </PanelFrame>
              </div>
            );
          })}
          </div>
        </div>

        {state.launchpadOpen && (
          <div className="fin-overlay-sheet" data-testid="launchpad-overlay">
            <div className="fin-overlay-header">
              <strong>LAUNCHPAD · 4-PANEL WORKSPACE</strong>
              <button
                type="button"
                className="fin-btn"
                onClick={() => setState((p) => ({ ...p, launchpadOpen: false }))}
              >
                Close
              </button>
            </div>
            <div className="fin-lpad-grid">
              {(['2x2', '1x2', '1x1'] as LayoutMode[]).map((mode) => (
                <button
                  key={mode}
                  type="button"
                  className="fin-btn"
                  onClick={() => setState((p) => ({ ...p, layoutMode: mode, launchpadOpen: false }))}
                >
                  Layout {mode}
                </button>
              ))}
            </div>
          </div>
        )}

        {state.appLauncherOpen && (
          <div className="fin-overlay-sheet" data-testid="app-launcher-overlay">
            <div className="fin-overlay-header">
              <strong>UNIFIED APP LAUNCHER (MFE REGISTRY)</strong>
              <button
                type="button"
                className="fin-btn"
                onClick={() => setState((p) => ({ ...p, appLauncherOpen: false }))}
              >
                Close
              </button>
            </div>
            <AppLauncherGrid
              items={MFE_REGISTRY.map((m) => ({
                id: m.id,
                label: `${m.mnemonic} · ${m.title}`,
                shortcut: m.shortcut,
              }))}
              onLaunch={(id) => executeCommand(id)}
            />
          </div>
        )}
        <StatusFooter
          left={`USER: ${authUser.username} · ROLES: ${authUser.roles.join(',')} · TENANT: ${authUser.tenantId} · MFA: ${authUser.mfaEnrolled ? 'ENROLLED' : 'UNENROLLED'}`}
          right={`LAYOUT: ${state.layoutMode.toUpperCase()} · THEME: ${state.theme.toUpperCase()} · DENSITY: ${state.density.toUpperCase()}`}
        />
      </TerminalShell>
    </div>
  );
};
