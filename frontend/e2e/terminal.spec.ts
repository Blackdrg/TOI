import { test, expect } from '@playwright/test';

const MENU_ROUTES = [
  { group: 'Dashboard', label: 'Overview', path: '/overview', id: 'overview' },
  { group: 'Trading', label: 'Blotter', path: '/execution', id: 'blotter' },
  { group: 'Trading', label: 'Order ticket', path: '/order', id: 'order' },
  { group: 'Trading', label: 'Depth', path: '/book', id: 'depth' },
  { group: 'Trading', label: 'Charts', path: '/quant', id: 'charts' },
  { group: 'Trading', label: 'RFQ', path: '/trading/rfq', id: 'rfq' },
  { group: 'Portfolio', label: 'Portfolios', path: '/portfolio', id: 'portfolios' },
  { group: 'Portfolio', label: 'Rebalance', path: '/portfolio/rebalance', id: 'rebalance' },
  { group: 'Risk', label: 'VaR', path: '/risk/var', id: 'var' },
  { group: 'Risk', label: 'Risk Matrix', path: '/risk/matrix', id: 'risk-matrix' },
  { group: 'Operations', label: 'Reconciliation', path: '/reconciliation', id: 'reconciliation' },
  { group: 'Operations', label: 'Approvals', path: '/approvals', id: 'approvals' },
  { group: 'Operations', label: 'Data quality', path: '/data-quality', id: 'data-quality' },
  { group: 'Compliance', label: 'Alerts', path: '/surveillance', id: 'alerts' },
  { group: 'Compliance', label: 'Audit', path: '/audit', id: 'audit' },
  { group: 'Research', label: 'Research', path: '/research', id: 'research' },
  { group: 'Research', label: 'Notebook', path: '/notebook', id: 'notebook' },
  { group: 'Research', label: 'IB Chat', path: '/research/chat', id: 'chat' },
  { group: 'Research', label: 'News wire', path: '/research/news', id: 'news' },
];

test.describe('TOI Institutional Terminal (1440x900)', () => {
  test('signs in against demo backend, clicks every menu item, and checks stock selector', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 });
    await page.goto('/');
    await expect(page.locator('body')).toBeVisible();
    await page.screenshot({ path: 'test-results/login-1440x900.png', fullPage: false });

    const userField = page.getByLabel(/username/i);
    if (await userField.isVisible().catch(() => false)) {
      await userField.fill('admin1');
      await page.getByLabel(/password/i).fill('DEDPOOL0101a$');
      await page.getByRole('button', { name: /sign in/i }).click();
    }

    const newPassField = page.getByPlaceholder(/New Password/i);
    if (await newPassField.isVisible({ timeout: 3000 }).catch(() => false)) {
      await newPassField.fill('FinOpsDemo2027!@#');
      await page.getByRole('button', { name: /Update Password/i }).click();
    }

    const sidebar = page.getByTestId('toi-sidebar');
    await expect(sidebar).toBeVisible({ timeout: 10000 });
    {
      const tickerSelect = page.getByTestId('global-ticker-selector');
      await tickerSelect.selectOption('AAPL');
      await expect(page).toHaveURL(/ticker=AAPL/);

      for (const item of MENU_ROUTES) {
        const link = sidebar.getByRole('link', { name: item.label, exact: true });
        if (!(await link.isVisible().catch(() => false))) {
          const groupBtn = sidebar.getByRole('button', { name: new RegExp(item.group, 'i') });
          if (await groupBtn.isVisible().catch(() => false)) {
            await groupBtn.click();
          }
        }
        await link.click();
        await expect(page).toHaveURL(new RegExp(item.path));
        await expect(page.getByTestId('workspace-main')).toBeVisible();
        await page.screenshot({ path: `test-results/menu-${item.id}-1440x900.png`, fullPage: false });
      }
    }
  });
});
