# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: terminal.spec.ts >> TOI Institutional Terminal (1440x900) >> signs in against demo backend, clicks every menu item, and checks stock selector
- Location: e2e\terminal.spec.ts:26:3

# Error details

```
Error: expect(locator).toBeVisible() failed

Locator: getByTestId('toi-sidebar')
Expected: visible
Timeout: 10000ms
Error: element(s) not found

Call log:
  - Expect "toBeVisible" getByTestId('toi-sidebar') with timeout 10000ms
  - waiting for getByTestId('toi-sidebar')

```

```yaml
- text: TOI · INSTITUTIONAL PLATFORM
- heading "Sign In" [level=2]
- text: Front-to-back trading, risk, reconciliation, and compliance.
- alert: Invalid username or password.
- textbox "Username": admin1
- textbox "Password": DEDPOOL0101a$
- button "Sign In"
```

# Test source

```ts
  1  | import { test, expect } from '@playwright/test';
  2  | 
  3  | const MENU_ROUTES = [
  4  |   { group: 'Dashboard', label: 'Overview', path: '/overview', id: 'overview' },
  5  |   { group: 'Trading', label: 'Blotter', path: '/execution', id: 'blotter' },
  6  |   { group: 'Trading', label: 'Order ticket', path: '/order', id: 'order' },
  7  |   { group: 'Trading', label: 'Depth', path: '/book', id: 'depth' },
  8  |   { group: 'Trading', label: 'Charts', path: '/quant', id: 'charts' },
  9  |   { group: 'Trading', label: 'RFQ', path: '/trading/rfq', id: 'rfq' },
  10 |   { group: 'Portfolio', label: 'Portfolios', path: '/portfolio', id: 'portfolios' },
  11 |   { group: 'Portfolio', label: 'Rebalance', path: '/portfolio/rebalance', id: 'rebalance' },
  12 |   { group: 'Risk', label: 'VaR', path: '/risk/var', id: 'var' },
  13 |   { group: 'Risk', label: 'Risk Matrix', path: '/risk/matrix', id: 'risk-matrix' },
  14 |   { group: 'Operations', label: 'Reconciliation', path: '/reconciliation', id: 'reconciliation' },
  15 |   { group: 'Operations', label: 'Approvals', path: '/approvals', id: 'approvals' },
  16 |   { group: 'Operations', label: 'Data quality', path: '/data-quality', id: 'data-quality' },
  17 |   { group: 'Compliance', label: 'Alerts', path: '/surveillance', id: 'alerts' },
  18 |   { group: 'Compliance', label: 'Audit', path: '/audit', id: 'audit' },
  19 |   { group: 'Research', label: 'Research', path: '/research', id: 'research' },
  20 |   { group: 'Research', label: 'Notebook', path: '/notebook', id: 'notebook' },
  21 |   { group: 'Research', label: 'IB Chat', path: '/research/chat', id: 'chat' },
  22 |   { group: 'Research', label: 'News wire', path: '/research/news', id: 'news' },
  23 | ];
  24 | 
  25 | test.describe('TOI Institutional Terminal (1440x900)', () => {
  26 |   test('signs in against demo backend, clicks every menu item, and checks stock selector', async ({ page }) => {
  27 |     await page.setViewportSize({ width: 1440, height: 900 });
  28 |     await page.goto('/');
  29 |     await expect(page.locator('body')).toBeVisible();
  30 |     await page.screenshot({ path: 'test-results/login-1440x900.png', fullPage: false });
  31 | 
  32 |     const userField = page.getByLabel(/username/i);
  33 |     if (await userField.isVisible().catch(() => false)) {
  34 |       await userField.fill('admin1');
  35 |       await page.getByLabel(/password/i).fill('DEDPOOL0101a$');
  36 |       await page.getByRole('button', { name: /sign in/i }).click();
  37 |     }
  38 | 
  39 |     const newPassField = page.getByPlaceholder(/New Password/i);
  40 |     if (await newPassField.isVisible({ timeout: 3000 }).catch(() => false)) {
  41 |       await newPassField.fill('FinOpsDemo2027!@#');
  42 |       await page.getByRole('button', { name: /Update Password/i }).click();
  43 |     }
  44 | 
  45 |     const sidebar = page.getByTestId('toi-sidebar');
> 46 |     await expect(sidebar).toBeVisible({ timeout: 10000 });
     |                           ^ Error: expect(locator).toBeVisible() failed
  47 |     {
  48 |       const tickerSelect = page.getByTestId('global-ticker-selector');
  49 |       await tickerSelect.selectOption('AAPL');
  50 |       await expect(page).toHaveURL(/ticker=AAPL/);
  51 | 
  52 |       for (const item of MENU_ROUTES) {
  53 |         const link = sidebar.getByRole('link', { name: item.label, exact: true });
  54 |         if (!(await link.isVisible().catch(() => false))) {
  55 |           const groupBtn = sidebar.getByRole('button', { name: new RegExp(item.group, 'i') });
  56 |           if (await groupBtn.isVisible().catch(() => false)) {
  57 |             await groupBtn.click();
  58 |           }
  59 |         }
  60 |         await link.click();
  61 |         await expect(page).toHaveURL(new RegExp(item.path));
  62 |         await expect(page.getByTestId('workspace-main')).toBeVisible();
  63 |         await page.screenshot({ path: `test-results/menu-${item.id}-1440x900.png`, fullPage: false });
  64 |       }
  65 |     }
  66 |   });
  67 | });
  68 | 
```