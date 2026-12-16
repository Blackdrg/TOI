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
});
