import { chromium } from 'playwright';
import fs from 'fs';

const dir = 'C:\\Users\\mehta\\.gemini\\antigravity\\brain\\76cd618e-dcc7-40b9-b35a-5cd7fa815aa2\\screenshots';
fs.mkdirSync(dir, { recursive: true });

const healthRes = await fetch('http://localhost:8081/actuator/health');
console.log('Health:', healthRes.status, await healthRes.text());

const browser = await chromium.launch({ headless: true });
const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
page.on('console', msg => { if (msg.type() === 'error') console.error('CONSOLE ERROR:', msg.text()); });

await page.goto('http://localhost:5173', { waitUntil: 'networkidle' });
await page.waitForSelector('[data-testid="terminal-auth-gate"]');
await page.screenshot({ path: `${dir}\\pw_before_login.png` });
console.log('Captured pw_before_login.png');

await page.fill('input[aria-label="Username"]', 'real_admin');
await page.fill('input[aria-label="Password"]', 'WrongPass123!');
await page.click('button[type="submit"]');
await page.waitForSelector('[role="alert"]');
await page.screenshot({ path: `${dir}\\pw_wrong_password.png` });
console.log('Captured pw_wrong_password.png');

await page.fill('input[aria-label="Password"]', 'StrongAdmin!2026#');
await page.click('button[type="submit"]');
await page.waitForSelector('[data-testid="terminal-password-change-gate"]');
await page.screenshot({ path: `${dir}\\pw_password_change.png` });
console.log('Captured pw_password_change.png');

await page.fill('input[aria-label="New Password"]', 'NewStrongAdmin!2026#');
await page.click('button[type="submit"]');
await page.waitForSelector('[data-testid="once-mfa-secret"]');
await page.screenshot({ path: `${dir}\\pw_mfa_secret_once.png` });
console.log('Captured pw_mfa_secret_once.png');

await page.click('button:has-text("Continue to Terminal")');
await page.waitForSelector('[data-testid="shell-panel-panel-1"]');
await page.screenshot({ path: `${dir}\\pw_logged_in.png` });
console.log('Captured pw_logged_in.png');

await page.click('button:has-text("Sign Out")');
await page.waitForSelector('[data-testid="terminal-auth-gate"]');
await page.screenshot({ path: `${dir}\\pw_signed_out.png` });
console.log('Captured pw_signed_out.png');

await browser.close();
