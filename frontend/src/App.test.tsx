import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from './App';
import { buildCsv } from './api/client';

describe('FinOps Operations Console', () => {
  it('validates empty login credentials without making network calls', () => {
    render(<App />);
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
    expect(screen.getByRole('alert')).toHaveTextContent('Username and password are required');
  });

  it('signs in, navigates module tabs, and validates order entry', async () => {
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
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'trader1' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'secret' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));

    await waitFor(() => expect(screen.getByText(/Signed in as trader1/)).toBeInTheDocument());

    // Navigate to EXECUTION tab and verify validation rejects empty ClientOrderId
    fireEvent.click(screen.getByRole('button', { name: 'EXECUTION' }));
    fireEvent.click(screen.getByRole('button', { name: 'Submit Order' }));
    expect(screen.getByRole('alert')).toHaveTextContent('ClientOrderId');

    // Navigate to RISK and SURVEILLANCE tabs
    fireEvent.click(screen.getByRole('button', { name: 'RISK' }));
    expect(screen.getByText('Risk Stress Suite')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'SURVEILLANCE' }));
    expect(screen.getByText('Compliance & Regulatory Reporting')).toBeInTheDocument();
  });

  it('formats CSV exports with proper escaping', () => {
    const csv = buildCsv(['Account', 'Note'], [['ACC-1', 'Price, "quote"']]);
    expect(csv).toBe('Account,Note\nACC-1,"Price, ""quote"""');
  });
});
