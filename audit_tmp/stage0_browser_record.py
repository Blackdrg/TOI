import os
import subprocess
import time
from pathlib import Path
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parent.parent
SHOT_DIR = ROOT / "docs" / "screenshots" / "stage0"
SHOT_DIR.mkdir(parents=True, exist_ok=True)

proc = subprocess.Popen(
    ["npx.cmd", "vite", "preview", "--port", "4173", "--strictPort"],
    cwd=str(ROOT / "frontend"),
    stdout=subprocess.PIPE,
    stderr=subprocess.PIPE,
)

try:
    time.sleep(2.5)
    with sync_playwright() as p:
        try:
            browser = p.chromium.launch(channel="msedge", headless=True)
        except Exception:
            browser = p.chromium.launch(channel="chrome", headless=True)
        page = browser.new_page(viewport={"width": 1440, "height": 900})

        def handle_api(route):
            url = route.request.url
            if "/kill-switch/status" in url:
                route.fulfill(status=200, content_type="application/json",
                              body='{"killSwitchActive":false,"marketDataHealthy":true,"riskChecksHealthy":true,"ordersAllowed":true}')
            elif "/audit/verify" in url:
                route.fulfill(status=200, content_type="application/json",
                              body='{"valid":true,"totalEvents":12,"failedSeqNo":null,"message":"OK"}')
            elif "/positions/replay" in url:
                route.fulfill(status=200, content_type="application/json",
                              body='[{"accountId":"ACC-1","instrumentId":"INST-AAPL","currency":"USD","netQuantity":100,"netCashImpact":-19500}]')
            elif "/risk/stress" in url:
                route.fulfill(status=200, content_type="application/json",
                              body='[{"scenarioName":"2008_GFC","marketLoss":100000,"liquidityHaircut":10000,"counterpartyLoss":5000,"totalStressLoss":115000}]')
            else:
                route.fulfill(status=200, content_type="application/json", body='[]')

        page.route("**/api/**", handle_api)
        page.goto("http://localhost:4173", wait_until="networkidle")
        page.screenshot(path=str(SHOT_DIR / "01_login.png"))

        page.get_by_label("Username").fill("admin1")
        page.get_by_label("Password").fill("change-me-admin")
        page.get_by_role("button", name="Sign In").click()
        page.get_by_text("Signed in as admin1").wait_for()
        page.screenshot(path=str(SHOT_DIR / "02_workspace_2x2.png"))

        # Test Ctrl+K focuses Command Bar
        page.keyboard.press("Control+k")
        assert page.evaluate("document.activeElement.getAttribute('aria-label')") == "Command Bar"

        # Test Alt+L toggles to 1x1 layout
        page.keyboard.press("Alt+l")
        page.get_by_role("button", name="LAYOUT: 1x1").wait_for()

        # Test Alt+1..9 across all 9 screens and record screenshots
        screens = [
            "overview", "ledger", "dataquality", "reconciliation",
            "risk", "surveillance", "execution", "approvals", "notebook"
        ]
        for idx, name in enumerate(screens, start=1):
            page.keyboard.press(f"Alt+{idx}")
            page.wait_for_timeout(150)
            page.screenshot(path=str(SHOT_DIR / f"03_{idx}_{name}.png"))

        browser.close()
        print(f"Captured {len(screens) + 2} screenshots in {SHOT_DIR}")
finally:
    proc.terminate()
    proc.wait(timeout=5)
