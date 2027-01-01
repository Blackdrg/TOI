import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { TerminalShellApp } from './TerminalShellApp';
import { TOI_NAV_GROUPS } from './navigationConfig';
import { OrderTicketWorkspace } from '../modules/order/OrderTicketWorkspace';
import { FinOpsApiClient } from '../api/client';

describe('Stage A: Repair verification', () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
    fetchMock.mockImplementation(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.includes('/api/v1/auth/login') || url.includes('/api/v1/auth/me')) {
        return new Response(
          JSON.stringify({ token: 'test-short-lived-token', expiresInSeconds: 900, username: 'admin', roles: ['ADMIN', 'COMPLIANCE_OFFICER', 'TRADER'], tenantId: 'DEFAULT', mfaEnabled: true }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }
      if (url.includes('/api/v1/execution/orders') && init?.method === 'POST') {
        return new Response(
          JSON.stringify({
            orderId: 'ORD-1001',
            clientOrderId: 'CID-1',
            instrumentId: 'NVDA',
            side: 'BUY',
            quantity: 1000,
            limitPrice: 100,
            state: 'ROUTED',
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }
      if (url.includes('/api/v1/surveillance/alerts')) {
        return new Response(JSON.stringify({ items: [], total: 0 }), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }
      if (url.includes('/api/v1/surveillance/reports')) {
        return new Response(
          JSON.stringify({ reportId: 'REP-1', jurisdiction: 'SEC', reportableCaseCount: 0, caseIds: [] }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }
      return new Response(JSON.stringify({ items: [] }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      });
    });
  });

  it('opens every sidebar menu item without hitting legacy placeholder and submits an order with X-MFA-Code header', async () => {
    render(<MemoryRouter><TerminalShellApp /></MemoryRouter>);

    // Sign in
    fireEvent.change(screen.getByPlaceholderText(/username/i), { target: { value: 'admin' } });
    fireEvent.change(screen.getByPlaceholderText(/password/i), { target: { value: 'admin123' } });
    fireEvent.click(screen.getByRole('button', { name: /sign in/i }));

    await waitFor(() => {
      expect(screen.getByTestId('toi-sidebar')).toBeTruthy();
    });

    // Ensure no second sidebar exists
    expect(document.querySelector('.fin-left-rail')).toBeNull();

    const sidebar = within(screen.getByTestId('toi-sidebar'));

    // Open every group and click every menu item
    for (const group of TOI_NAV_GROUPS) {
      const groupBtn = sidebar.getByRole('button', { name: new RegExp(`^${group.label}\\s*[▾▸]$`, 'i') });
      if (groupBtn.textContent?.includes('▸')) {
        fireEvent.click(groupBtn);
      }
      for (const item of group.items) {
        const itemLink = sidebar.getByRole('link', { name: item.label });
        expect(itemLink).toHaveAttribute('href', item.path);
        fireEvent.click(itemLink);
        expect(document.body.innerHTML).not.toContain('SANDBOXED LEGACY VIEW');
      }
    }

  });

  it('submits an order with X-MFA-Code header', async () => {
    const client = new FinOpsApiClient('admin', 'admin123');
    await client.submitOrder({
      clientOrderId: 'CID-1',
      accountId: 'ACC-1',
      instrumentId: 'NVDA',
      side: 'BUY',
      quantity: 1000,
      limitPrice: 100,
      mfaCode: '123456',
    });

    const orderPost = fetchMock.mock.calls.find(
      ([url, init]) => String(url).includes('/api/v1/execution/orders') && init?.method === 'POST'
    );
    expect(orderPost).toBeTruthy();
    const headers = new Headers(orderPost?.[1]?.headers);
    expect(headers.get('X-MFA-Code')).toBe('123456');
  });
});
