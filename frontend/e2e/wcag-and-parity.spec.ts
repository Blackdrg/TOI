import { test, expect } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

const REFERENCE_ROUTES = [
  { name: 'Overview', path: '/overview' },
  { name: 'Reconciliation', path: '/reconciliation' },
  { name: 'Execution', path: '/execution' },
  { name: 'Surveillance', path: '/surveillance' },
  { name: 'Dashboard', path: '/dashboard' },
  { name: 'Portfolio', path: '/portfolio' },
  { name: 'VaR', path: '/var' },
  { name: 'Risk Matrix', path: '/risk-matrix' },
  { name: 'Research', path: '/research' },
  { name: 'Gallery', path: '/gallery' },
];

test.describe('1440x900 Live Parity & WCAG AA Audit', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  for (const route of REFERENCE_ROUTES) {
    test(`${route.name} renders cleanly at 1440x900 with 0 critical/serious WCAG violations`, async ({ page }) => {
      await page.goto(route.path, { waitUntil: 'networkidle' });
      const results = await new AxeBuilder({ page })
        .withTags(['wcag2a', 'wcag2aa'])
        .analyze();
      const severe = results.violations.filter(
        (v) => v.impact === 'critical' || v.impact === 'serious',
      );
      expect(severe, `WCAG violations on ${route.name}`).toEqual([]);
      await expect(page).toHaveScreenshot(`${route.name.toLowerCase().replace(/\s+/g, '-')}-1440x900.png`, {
        fullPage: false,
      });
    });
  }
});
