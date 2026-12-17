# Stage 1: Terminal Keymap & Mnemonic Specification

## 1. Preserved Muscle Memory (Stage 0 Guarantees)
Every existing Stage 0 shortcut remains intact and tested across all future stages:
- `Ctrl+K` (or `/` when not typing in an input, or `F2`): Focus Terminal Command Line.
- `Alt+L`: Toggle Layout (`1x1` <-> `2x2` 4-stream grid).
- `Alt+1` .. `Alt+9`: Switch active panel directly to screens 1–9 (`overview`, `ledger`, `dataquality`, `reconciliation`, `risk`, `surveillance`, `execution`, `approvals`, `notebook`).

## 2. Terminal Command Grammar
```text
[<CONTEXT>] <MNEMONIC> [<PARAM>...] [<GO | Enter>]
```
Examples:
- `AAPL RISK VAR <Enter>` -> Sets active panel FDC3 context to `AAPL` and opens `risk` on the VaR tab.
- `CTX MSFT` -> Broadcasts `MSFT` to the active panel's FDC3 color group (`Red` / `Blue` / `Green` / `Amber`).
- `TENANT1 EXEC BLOTTER` -> Opens live execution blotter scoped to `TENANT1` (if authorised).
- `RECON BREAKS` -> Opens open reconciliation exceptions queue.
- `WHATIF +1000 AAPL` -> Opens What-If Simulation Workspace and stages `+1000 AAPL`.
- `LPAD` -> Opens Launchpad workspace.
- `APPS` -> Opens Unified App Launcher.
- `? why did var breach` -> Routes read-only query to Copilot Drawer (`Alt+A`).

## 3. Global & Panel Keyboard Shortcuts
| Shortcut | Action | Scope |
|---|---|---|
| `Ctrl+K` / `F2` / `/` | Focus command line | Global |
| `Alt+1`..`Alt+9` | Switch active panel to module 1..9 | Active Panel |
| `Alt+0` | Switch to Launchpad (`LPAD`) | Global |
| `Alt+L` | Cycle layout (`1x1` -> `2x1` -> `2x2`) | Workspace |
| `Alt+Space` | Open Unified App Launcher (`APPS`) | Global |
| `Alt+A` | Toggle Copilot Drawer | Global |
| `Alt+W` | Open What-If Simulation Workspace | Global |
| `Ctrl+Tab` / `Ctrl+Shift+Tab` | Next / Previous tab in carousel tab bar | Active Panel |
| `Ctrl+W` | Close active tab | Active Panel |
| `Ctrl+Shift+T` | Reopen last closed tab | Active Panel |
| `Ctrl+1`..`Ctrl+4` | Focus Panel 1..4 in 4-stream grid | Workspace |
| `Arrow Keys` / `j` `k` `h` `l` | Navigate high-density grid cells | Focused Grid |
| `Enter` | Drill down (`Portfolio -> Position -> Order -> Fill -> Ledger`) | Focused Grid Row |
| `Backspace` / `Esc` | Step up drill-down hierarchy or close modal/palette | Focused Panel |
