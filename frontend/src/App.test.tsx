import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from './App';
import { buildCsv } from './api/client';

describe('FinOps Operations Console — Screens, Roles & Error States', () => {
  it('validates empty login credentials without making network calls', () => {
    render(<App />);
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
    expect(screen.getByRole('alert')).toHaveTextContent('Username and password are required');
  });

  it('displays HTTP 403/401 error banner on unauthorized login', async () => {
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

  it('signs in and renders every module screen with validation and exports', async () => {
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

    fireEvent.click(screen.getByRole('button', { name: 'OVERVIEW' }));
    expect(screen.getByText('Audit Chain')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'LEDGER' }));
    expect(screen.getByText('Bitemporal Positions')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'DATAQUALITY' }));
    expect(screen.getByText(/Data Quality Conflicts/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'RECONCILIATION' }));
    expect(screen.getByText(/Reconciliation & Exceptions/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'RISK' }));
    expect(screen.getByText('Risk Stress Suite')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'SURVEILLANCE' }));
    expect(screen.getByText('Compliance & Regulatory Reporting')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'EXECUTION' }));
    fireEvent.click(screen.getByRole('button', { name: 'Submit Order' }));
    expect(screen.getByRole('alert')).toHaveTextContent('ClientOrderId');

    fireEvent.click(screen.getByRole('button', { name: 'APPROVALS' }));
    expect(screen.getByText('Maker-Checker Approvals')).toBeInTheDocument();
  });

  it('formats CSV exports with proper escaping', () => {
    const csv = buildCsv(['Account', 'Note'], [['ACC-1', 'Price, "quote"']]);
    expect(csv).toBe('Account,Note\nACC-1,"Price, ""quote"""');
  });
});
