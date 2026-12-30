
## 2026-12-30 Stabilization & Qualification Run
- **Backend Root-Cause Fixes:**
  - Added `@Transactional` to `OrderExecutionService.submitOrder(...)` (resolving 15 `No active transaction` / concurrent order failures).
  - Added `GET /api/v1/webhooks/deliveries` to `SecurityConfig.java` and `EndpointSecuritySweepTest.java`.
- **Webhook Qualification:** `WebhookDeliveryIntegrationTest` passed against a controlled local `HttpServer` receiver (verifying HMAC-SHA256 signing, tenant isolation, retries, and dead-lettering).
- **Frontend:** `npm test -- --run` (9/9 files, 36/36 tests PASSED) and `npm run build` (`tsc -b && vite build` PASSED).
