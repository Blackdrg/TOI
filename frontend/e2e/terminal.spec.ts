import { test, expect } from '@playwright/test';

test.describe('TOI Institutional Terminal (1440x900)', () => {
  test('renders sign-in gate and captures baseline screenshot', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 });
    await page.goto('/');
    await expect(page.locator('body')).toBeVisible();
    await page.screenshot({ path: '../docs/design/references/login-1440x900.png', fullPage: false });
  });
});
