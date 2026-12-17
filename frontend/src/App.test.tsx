import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from './App';
import { buildCsv } from './api/client';

describe('FinOps Institutional Terminal — FDC3, Notebook, Keyboard & Error States', () => {
  it('validates empty login credentials without making network calls', () => {
    render(<App />);
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
    expect(screen.getByRole('alert')).toHaveTextContent('Username and password are required');
  });

  it('displays HTTP 401 error banner on unauthorized login', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: false,
      status: 401,
      text: async () => 'Unauthorized'
    }) as unknown as typeof fetch;

    render(<App />);
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'baduser' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'badpass' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));

    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('HTTP 401'));
  });

  it('renders 2x2 multi-window workspace, broadcasts FDC3 context via command bar, and validates order entry', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({
        killSwitchActive: false,
        marketDataHealthy: true,
        riskChecksHealthy: true,
        ordersAllowed: true
      })
    }) as unknown as typeof fetch;

    render(<App />);
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'compliance1' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'secret' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));

    await waitFor(() => expect(screen.getByText(/Signed in as compliance1/)).toBeInTheDocument());

    // Verify 2x2 workspace renders Overview, Risk, Execution, and Computational Notebook simultaneously
    expect(screen.getByText('Audit Chain')).toBeInTheDocument();
    expect(screen.getByText('Risk Stress Suite')).toBeInTheDocument();
    expect(screen.getByText('Order Entry & Kill Switch')).toBeInTheDocument();
    expect(screen.getByText(/NOTEBOOK \/\/ FDC3 CTX:/)).toBeInTheDocument();

    // Command bar FDC3 broadcast updates Instrument input and Notebook context
    fireEvent.change(screen.getByLabelText('Command Bar'), { target: { value: 'MSFT <GO>' } });
    fireEvent.click(screen.getByRole('button', { name: 'GO' }));
    expect(screen.getByLabelText('Instrument')).toHaveValue('INST-MSFT');
    expect(screen.getByText(/FDC3\[GLOBAL\] -> MSFT/)).toBeInTheDocument();

    // Order validation rejects empty ClientOrderId
    fireEvent.click(screen.getByRole('button', { name: 'Submit Order' }));
    expect(screen.getByRole('alert')).toHaveTextContent('ClientOrderId');

    // Switch active pane to SURVEILLANCE and APPROVALS
    fireEvent.click(screen.getByRole('button', { name: 'SURVEILLANCE' }));
    expect(screen.getByText('Compliance & Regulatory Reporting')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'APPROVALS' }));
    expect(screen.getByText('Maker-Checker Approvals')).toBeInTheDocument();
  });

  it('formats CSV exports with proper escaping', () => {
    const csv = buildCsv(['Account', 'Note'], [['ACC-1', 'Price, "quote"']]);
    expect(csv).toBe('Account,Note\nACC-1,"Price, ""quote"""');
  });

  it('navigates and exercises every frontend screen (all 9 modules)', async () => {
    globalThis.fetch = vi.fn().mockImplementation(async (url: string) => {
      if (url.includes('/kill-switch/status')) {
        return { ok: true, json: async () => ({ killSwitchActive: false, marketDataHealthy: true, riskChecksHealthy: true, ordersAllowed: true }) };
      }
      if (url.includes('/positions/replay')) {
        return { ok: true, json: async () => [{ accountId: 'ACC-1', instrumentId: 'INST-AAPL', currency: 'USD', netQuantity: 100, netCashImpact: -19500 }] };
      }
      if (url.includes('/data-quality/conflicts/open')) {
        return { ok: true, json: async () => [{ conflictId: 'C1', entityType: 'PRICE', entityId: 'INST-AAPL', fieldName: 'close', chosenSource: 'BBG', chosenValue: '195.0', status: 'OPEN' }] };
      }
      if (url.includes('/reconciliation/run')) {
        return { ok: true, json: async () => ({ exactMatches: 1 }) };
      }
      if (url.includes('/reconciliation/exceptions/open')) {
        return { ok: true, json: async () => [{ exceptionId: 'E1', breakType: 'PRICE', owner: 'ops_maker', failProbability: 0.25, suggestedFix: 'Verify', status: 'OPEN' }] };
      }
      if (url.includes('/risk/stress')) {
        return { ok: true, json: async () => [{ scenarioName: '2008_GFC', marketLoss: 100000, liquidityHaircut: 10000, counterpartyLoss: 5000, totalStressLoss: 115000 }] };
      }
      if (url.includes('/surveillance/reports')) {
        return { ok: true, json: async () => ({ jurisdiction: 'SEC_FINRA', totalCases: 0 }) };
      }
      if (url.includes('/approvals')) {
        return { ok: true, json: async () => ({ requestId: 'APR-1', status: 'PENDING' }) };
      }
      return { ok: true, json: async () => ({ valid: true, totalEvents: 5 }) };
    }) as unknown as typeof fetch;

    render(<App />);
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'admin1' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'secret' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
    await waitFor(() => expect(screen.getByText(/Signed in as admin1/)).toBeInTheDocument());

    // 1. Overview
    expect(screen.getByText('Audit Chain')).toBeInTheDocument();
    // 2. Ledger
    fireEvent.click(screen.getByRole('button', { name: 'LEDGER' }));
    expect(screen.getByText('Bitemporal Positions')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Replay Positions' }));
    await waitFor(() => expect(screen.getByText('ACC-1')).toBeInTheDocument());
    // 3. Data Quality
    fireEvent.click(screen.getByRole('button', { name: 'DATAQUALITY' }));
    expect(screen.getByText(/Data Quality Conflicts/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Load Open Conflicts' }));
    await waitFor(() => expect(screen.getByText('PRICE:INST-AAPL')).toBeInTheDocument());
    // 4. Reconciliation
    fireEvent.click(screen.getByRole('button', { name: 'RECONCILIATION' }));
    expect(screen.getByText(/Reconciliation & Exceptions/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Run Recon' }));
    await waitFor(() => expect(screen.getByText('25.0%')).toBeInTheDocument());
    // 5. Risk (Pane 2 already shows Risk in 2x2 layout, so multiple headings/buttons exist)
    fireEvent.click(screen.getByRole('button', { name: 'RISK' }));
    expect(screen.getAllByText('Risk Stress Suite').length).toBeGreaterThanOrEqual(1);
    fireEvent.click(screen.getAllByRole('button', { name: 'Run Standard Stress' })[0]);
    await waitFor(() => expect(screen.getAllByText('2008_GFC').length).toBeGreaterThanOrEqual(1));
    // 6. Surveillance
    fireEvent.click(screen.getByRole('button', { name: 'SURVEILLANCE' }));
    expect(screen.getByText('Compliance & Regulatory Reporting')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Generate SEC/FINRA Report' }));
    await waitFor(() => expect(screen.getByText(/SEC_FINRA/)).toBeInTheDocument());
    // 7. Execution (Pane 3 already shows Execution in 2x2 layout)
    fireEvent.click(screen.getByRole('button', { name: 'EXECUTION' }));
    expect(screen.getAllByText('Order Entry & Kill Switch').length).toBeGreaterThanOrEqual(1);
    // 8. Approvals
    fireEvent.click(screen.getByRole('button', { name: 'APPROVALS' }));
    expect(screen.getByText('Maker-Checker Approvals')).toBeInTheDocument();
    // 9. Notebook (Pane 4 already shows Notebook in 2x2 layout)
    fireEvent.click(screen.getByRole('button', { name: 'NOTEBOOK' }));
    expect(screen.getAllByText(/NOTEBOOK \/\/ FDC3 CTX:/).length).toBeGreaterThanOrEqual(1);
  });

  it.each([
    { user: 'trader1', role: 'TRADER', forbiddenTab: 'SURVEILLANCE', forbiddenBtn: 'Generate SEC/FINRA Report' },
    { user: 'ops_maker', role: 'OPS_MAKER', forbiddenTab: 'SURVEILLANCE', forbiddenBtn: 'Generate SEC/FINRA Report' },
    { user: 'ops_checker', role: 'OPS_CHECKER', forbiddenTab: 'APPROVALS', forbiddenBtn: 'Submit Sample Approval' },
    { user: 'compliance1', role: 'COMPLIANCE_OFFICER', forbiddenTab: 'APPROVALS', forbiddenBtn: 'Submit Sample Approval' },
    { user: 'admin1', role: 'ADMIN', forbiddenTab: null, forbiddenBtn: null }
  ])('supports role $role ($user) login and surfaces 403 on unauthorized actions', async ({ user, forbiddenTab, forbiddenBtn }) => {
    globalThis.fetch = vi.fn().mockImplementation(async (url: string) => {
      if (url.includes('/kill-switch/status')) {
        return { ok: true, json: async () => ({ killSwitchActive: false, marketDataHealthy: true, riskChecksHealthy: true, ordersAllowed: true }) };
      }
      if (forbiddenTab) {
        return { ok: false, status: 403, text: async () => 'Forbidden' };
      }
      return { ok: true, json: async () => ({ requestId: 'APR-ADMIN', status: 'PENDING' }) };
    }) as unknown as typeof fetch;

    render(<App />);
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: user } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'pass123' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
    await waitFor(() => expect(screen.getByText(new RegExp(`Signed in as ${user}`))).toBeInTheDocument());

    if (forbiddenTab && forbiddenBtn) {
      fireEvent.click(screen.getByRole('button', { name: forbiddenTab }));
      fireEvent.click(screen.getByRole('button', { name: forbiddenBtn }));
      await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('HTTP 403'));
    } else {
      fireEvent.click(screen.getByRole('button', { name: 'APPROVALS' }));
      fireEvent.click(screen.getByRole('button', { name: 'Submit Sample Approval' }));
      await waitFor(() => expect(screen.getByText(/Approval submitted/)).toBeInTheDocument());
    }
  });

  it('displays VaR breach flag and blocking alert in Risk screen when limitBreached is true', async () => {
    globalThis.fetch = vi.fn().mockImplementation(async (url: string) => {
      if (url.includes('/kill-switch/status')) {
        return { ok: true, json: async () => ({ killSwitchActive: false, marketDataHealthy: true, riskChecksHealthy: true, ordersAllowed: true }) };
      }
      if (url.includes('/risk/var')) {
        return {
          ok: true,
          json: async () => ({
            runId: 'VAR-1',
            accountId: 'ACC-1',
            method: 'PARAMETRIC',
            varAmount: 55000,
            expectedShortfall: 68000,
            currency: 'USD',
            limitBreached: true,
            breachMessage: 'VAR_LIMIT_BREACHED: 55000 > 1000'
          })
        };
      }
      return { ok: true, json: async () => ({}) };
    }) as unknown as typeof fetch;

    render(<App />);
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'trader1' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'pass123' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
    await waitFor(() => expect(screen.getByText(/Signed in as trader1/)).toBeInTheDocument());

    fireEvent.click(screen.getAllByRole('button', { name: 'Run VaR (99%)' })[0]);
    await waitFor(() =>
      expect(screen.getByRole('alert')).toHaveTextContent('VAR BREACH (RISK-INCREASING ORDERS BLOCKED): VAR_LIMIT_BREACHED: 55000 > 1000')
    );
  });

  it('supports keyboard shortcuts Ctrl+K, Alt+L, and Alt+1..9 across all screens', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({ killSwitchActive: false, marketDataHealthy: true, riskChecksHealthy: true, ordersAllowed: true })
    }) as unknown as typeof fetch;

    render(<App />);
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'admin1' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'change-me-admin' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
    await waitFor(() => expect(screen.getByText(/Signed in as admin1/)).toBeInTheDocument());

    // Ctrl+K focuses command bar
    fireEvent.keyDown(window, { key: 'k', ctrlKey: true });
    expect(document.activeElement).toBe(screen.getByLabelText('Command Bar'));

    // Alt+L toggles 2x2 <-> 1x1 layout
    expect(screen.getByRole('button', { name: 'LAYOUT: 2x2' })).toBeInTheDocument();
    fireEvent.keyDown(window, { key: 'l', altKey: true });
    expect(screen.getByRole('button', { name: 'LAYOUT: 1x1' })).toBeInTheDocument();

    // Alt+1..9 switches focused pane across all 9 modules
    const expectedModules = [
      'Audit Chain',
      'Bitemporal Positions',
      'Data Quality Conflicts',
      'Reconciliation & Exceptions',
      'Risk Stress Suite',
      'Compliance & Regulatory Reporting',
      'Order Entry & Kill Switch',
      'Maker-Checker Approvals',
      'NOTEBOOK // FDC3 CTX:'
    ];
    for (let i = 0; i < expectedModules.length; i++) {
      fireEvent.keyDown(window, { key: String(i + 1), altKey: true });
      expect(screen.getByText(new RegExp(expectedModules[i]))).toBeInTheDocument();
    }
  });
});
