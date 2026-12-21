import pathlib
from playwright.sync_api import sync_playwright

root = pathlib.Path(r"c:\Users\mehta\Desktop\TOI")
proto = (root / "docs" / "stage1" / "prototype.html").as_uri()
shots = root / "docs" / "screenshots" / "stage1"
shots.mkdir(parents=True, exist_ok=True)

with sync_playwright() as p:
    browser = p.chromium.launch(channel="msedge", headless=True)
    page = browser.new_page(viewport={"width": 1440, "height": 900})
    page.goto(proto)
    page.wait_for_selector(".panel")
    assert page.locator(".panel").count() == 4, "Expected 4 panels in 2x2 mode"
    page.screenshot(path=str(shots / "01_prototype_2x2.png"))

    page.fill("#cmd", "NVDA RISK")
    page.press("#cmd", "Enter")
    page.wait_for_timeout(150)
    ctx_texts = [el.inner_text() for el in page.locator(".panel-header").all()]
    assert sum("CTX:NVDA" in t for t in ctx_texts) >= 2, f"Expected FDC3 Red panels synced to NVDA, got {ctx_texts}"
    page.screenshot(path=str(shots / "02_fdc3_nvda_sync.png"))

    page.fill("#cmd", "LPAD")
    page.press("#cmd", "Enter")
    page.wait_for_selector("#launchpad.open")
    page.screenshot(path=str(shots / "03_launchpad.png"))

    page.keyboard.press("Escape")
    page.fill("#cmd", "APPS")
    page.press("#cmd", "Enter")
    page.wait_for_selector("#apps.open")
    page.screenshot(path=str(shots / "04_app_launcher.png"))

    browser.close()
print("STAGE1_PROTOTYPE_VERIFIED: 4 panels, FDC3 sync, Launchpad, App Launcher PASS")
