# TOI Go-Live Roadmap

Save as `docs/GO_LIVE_ROADMAP.md`. Based on TOI_2.zip. It sets the order of work. `BUILD_SPEC.md` remains the feature list, but **all its ticks are void**.

## How progress is judged

A phase is done only when **you** have run its check and seen it pass. The coding tool cannot mark its own work. Keep each phase in its own commit so it can be undone.

For every feature, "working" means all five: the screen control, the API call, the backend rule, the database record, and a test. Reload the page afterwards: the change must still be there.

## Phase 1. Make it build and run

- Fix the type errors in `routes.tsx` and `TerminalShellApp.tsx`.
- Fix the Portfolio and Depth crashes.
- Fix first-time password change and MFA setup to use the login token.
- Add an error boundary so one broken page cannot blank the app.
- Add a type check to the normal test command.
- Confirm the Java tests run in full.

**Your check:** the commands below all succeed, a new user can set a password and MFA, and every menu page opens.

```text
cd frontend
npm ci
npm run build
npm test
cd ..
.\gradlew.bat clean test
```

## Phase 2. One-command local system

- Start PostgreSQL with Docker Compose; backend with the `demo` profile; frontend with `npm run dev`.
- Create the first admin from `FINOPS_BOOTSTRAP_ADMIN_USER` and `FINOPS_BOOTSTRAP_ADMIN_PASSWORD`.
- Create demo users for each role, so maker and checker are different people.
- Make Kafka and ClickHouse optional in development.
- Add a browser test suite that runs against the real backend, not a stand-in.

**Your check:** on a fresh database, sign in as each role and see demo data.

## Phase 3. Wire what the backend already offers

The backend has these, but no screen uses them. This is the quickest real gain.

| Screen feature | Backend endpoint |
| --- | --- |
| Close or decide an alert | `POST surveillance/cases/{id}/decide` |
| Rule designer, approval, scan, metrics | `surveillance/rules`, `scan`, `metrics` |
| Replace an order; record fills | `execution/orders/{id}/replace`, `fills` |
| Reset the kill switch | `execution/kill-switch/reset` |
| VaR backtest, limit override, rebalance | `risk/backtest`, `risk/overrides`, `risk/rebalance` |
| Exposure, implied volatility, bond analytics | `risk/exposure`, `options/implied-vol`, `fixed-income` |
| Cash and position reconciliation, confirmations | `reconciliation/...` |
| NAV | `ledger/nav` |
| Tickets, agreements, watchlists, notifications, snapshots | `data/...` (read only; add create and update) |
| Saved layouts and views | `workspace/layout` |
| User administration | `users` |
| Webhooks, audit list, help search, chat history | `webhooks`, `audit`, `kb/search`, `chat/messages` |

**Your check:** for each row, do the action, reload, and see it saved.

## Phase 4. Build the missing backend

| Needed for | Build |
| --- | --- |
| Alerts | Eight detectors, assignment, comments, attachments, case report |
| Reconciliation | Fund review batches, three source feeds, matching, saved workflow steps |
| Value at Risk | VaR from real holdings and price history, delta-gamma, daily history, limits store |
| Execution | Stop orders, time in force, child routes, simulated exchange, trades and depth feed, presets |
| Portfolio | Portfolios, targets, grouped holdings, market value, strategies, blog |
| Overview | Intraday P&L, margin, venue volume split, alert stream |
| Risk matrix | Fund statistics (Sharpe, alpha, beta, Sortino, tracking error), sector and regional figures |
| Research | Factor model, exposures, screeners, fundamentals, macro series |
| Widgets | Events calendar, issuer and country exposure, ratings |
| Data | Two years of prices, several funds, many instruments, all tenant-tagged |

Every new endpoint needs a role rule, a tenant filter and a test.

**Your check:** no typed-in business figure remains. NAV, VaR returns, limits and factor split all come from the database.

## Phase 5. Screens, one at a time

Order: Alerts, Reconciliation, Execution, Overview, Widgets, Portfolio, VaR, Risk matrix, Research.

For each: build the layout from the reference image, connect every control, add a browser test, and save a 1440×900 screenshot.

**Your check:** put the screenshot beside the reference. Every panel, chart, column and button must be there, and clicking each does something real. Only then start the next screen.

## Phase 6. Real outside services

Each needs your account, key or contract. Until then the screen says SIMULATED or "not connected".

| Service | Used for |
| --- | --- |
| Market data vendor | Live prices, history, depth |
| AI model API key | Ask AI, read only |
| Broker or FIX gateway | Real order routing |
| Fundamentals, filings, short interest | Research pages |
| Email provider | Notifications |

## Phase 7. Deploy

- Build the frontend and serve it with a web server that forwards `/api` and `/ws` to the backend. The current `Dockerfile` builds only the backend.
- Set `FINOPS_SERVER_ADDRESS=0.0.0.0` in the container. The default accepts connections only from inside it.
- Set `FINOPS_WS_ALLOWED_ORIGINS` to your web address; it lists only localhost now.
- Build with the Gradle wrapper in the `Dockerfile`, so it matches your tested version.
- HTTPS, secrets outside the repository, PostgreSQL backups with a tested restore.
- Never run the `demo` profile in production.
- Logs, health checks, alerts, and a rollback procedure.
- A real CI pipeline running build, tests and browser tests on each change.
- Add the India trading calendar for 2027; only 2026 is listed.

**Your check:** deploy to a test server, run every browser test against it, restore a backup, and roll back once.

## Phase 8. Before real users or money

Independent security test, legal and regulatory review, market data licences, a trial period with simulated trading, and a named person responsible for operations.

## Instruction to paste for each phase

```text
Read docs/GO_LIVE_ROADMAP.md. Do Phase <number> only.
Do not tick boxes or write "complete". When you stop, give me:
1. the files changed,
2. the full output of the build and all tests,
3. the exact steps for me to check it,
4. what does not work yet.
Never replace missing data with typed values. Never create empty folders,
placeholder files or parity scores.
```

For Phase 5, name one screen as well.
