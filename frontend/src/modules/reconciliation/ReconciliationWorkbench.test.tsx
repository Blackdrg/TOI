import { render, screen, fireEvent } from '@testing-library/react';
import { describe, it, expect, vi } from 'vitest';
import { ReconciliationWorkbench } from './ReconciliationWorkbench';
import type { FinOpsApiClient } from '../../api/client';

describe('Screen 02: ReconciliationWorkbench', () => {
  it('toggles details, recalculates NAV, and wires MFA approve/send-back', async () => {
    const mockClient = {
      getOpenExceptions: vi.fn().mockResolvedValue([
        { exceptionId: 'EX-1', exceptionType: 'CASH', severity: 'HIGH', owner: 'ops1', failProbability: 0.12, estimatedPenalty: 1200, status: 'OPEN' },
      ]),
      runReconciliation: vi.fn().mockResolvedValue({ matched: 1 }),
      decideException: vi.fn().mockResolvedValue({ exceptionId: 'EX-1', status: 'APPROVED' }),
    } as unknown as FinOpsApiClient;

    render(<ReconciliationWorkbench apiClient={mockClient} username="ops1" />);

    expect(await screen.findByTestId('nav-per-share')).toHaveTextContent('No data');

    // Recalculate NAV
    fireEvent.click(screen.getByRole('button', { name: 'Recalculate NAV' }));
    expect(screen.getByText(/No data: fund assets, liabilities, and shares are not loaded/i)).toBeInTheDocument();

    // Hide & Show Details
    fireEvent.click(screen.getByRole('button', { name: 'Hide Details' }));
    expect(screen.queryByTestId('nav-per-share')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Show Details' }));
    expect(screen.getByTestId('nav-per-share')).toBeInTheDocument();

    // MFA input + Approve
    const mfaInput = screen.getByLabelText('Reconciliation MFA Code');
    fireEvent.change(mfaInput, { target: { value: '123456' } });
    fireEvent.click(screen.getByRole('button', { name: /APPROVE & RECONCILE/i }));
    expect(mockClient.decideException).toHaveBeenCalledWith('EX-1', true, 'Approved via Operations Team Review', 123456);
  });
});
