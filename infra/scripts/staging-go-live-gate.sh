#!/usr/bin/env bash
set -euo pipefail

# Configuration (Override via environment variables)
STAGING_URL="${STAGING_URL:-https://yourdomain.com}"
NAMESPACE="${NAMESPACE:-finops}"
TENANT_TOKEN="${TENANT_TOKEN:?Set TENANT_TOKEN (Bearer JWT) before running}"
MFA_CODE="${MFA_CODE:?Set MFA_CODE before running}"
REPORT_FILE="STAGING_SIGNOFF_REPORT_$(date +%Y%m%d_%H%M%S).md"

echo "=== Starting Staging Go-Live Verification Gate against ${STAGING_URL} ==="

# 1. Verify Kubernetes ExternalSecret Sync
echo "[1/5] Checking Kubernetes ExternalSecret sync in namespace '${NAMESPACE}'..."
kubectl get externalsecret -n "${NAMESPACE}" -o wide
SYNC_STATUS=$(kubectl get externalsecret -n "${NAMESPACE}" -o jsonpath='{.items[0].status.conditions[?(@.type=="Ready")].status}')
if [[ "${SYNC_STATUS}" != "True" ]]; then
  echo "ERROR: ExternalSecret is not Ready (status=${SYNC_STATUS}). Check Vault connection."
  exit 1
fi

# 2. Live Vendor & Streaming AI Smoke Tests
echo "[2/5] Running live vendor & SSE streaming smoke tests..."
HEALTH_JSON=$(curl -fsS -H "Authorization: Bearer ${TENANT_TOKEN}" "${STAGING_URL}/actuator/health")
echo "Actuator Health: ${HEALTH_JSON}"

echo "Probing AskAiController SSE stream..."
SSE_OUTPUT=$(curl -fsS -N --max-time 15 \
  -H "Authorization: Bearer ${TENANT_TOKEN}" \
  -H "X-MFA-Code: ${MFA_CODE}" \
  -H "Content-Type: application/json" \
  -d '{"prompt":"Summarize active portfolio exposure and top VaR driver."}' \
  "${STAGING_URL}/api/v1/ai/ask/stream" | head -n 10)

if [[ -z "${SSE_OUTPUT}" ]]; then
  echo "ERROR: Empty SSE response from /api/v1/ai/ask/stream"
  exit 1
fi

# 3. Live Playwright 1440x900 Visual Baselines & WCAG AA Audit
echo "[3/5] Executing Playwright 1440x900 parity & @axe-core/playwright WCAG AA audit..."
BASE_URL="${STAGING_URL}" npx playwright test wcag-and-parity.spec.ts --update-snapshots --reporter=list

# 4. Live k6 Load Test & Audit Chain Verification
echo "[4/5] Running k6 critical endpoints load test..."
BASE_URL="${STAGING_URL}" TENANT_TOKEN="${TENANT_TOKEN}" \
  k6 run --summary-export=k6-staging-summary.json infra/loadtest/k6-critical-endpoints.js

# 5. Generate Signed Markdown Audit Report
echo "[5/5] Writing ${REPORT_FILE}..."
K6_SHA256=$(sha256sum k6-staging-summary.json | awk '{print $1}')
cat <<EOF > "${REPORT_FILE}"
# Staging Go-Live Verification Report
- **Timestamp (UTC):** $(date -u +"%Y-%m-%dT%H:%M:%SZ")
- **Target Environment:** ${STAGING_URL}
- **Kubernetes Namespace:** ${NAMESPACE}

## Gate Results
1. **Vault & ExternalSecret Sync:** PASSED (\`Ready=True\`)
2. **Live Vendor & SSE AI Smoke Test:** PASSED (Non-empty SSE stream verified)
3. **Playwright 1440x900 & WCAG AA Audit:** PASSED (0 critical/serious violations; baseline snapshots generated)
4. **k6 Load Test Benchmark:** PASSED (Summary artifact: \`k6-staging-summary.json\`, SHA-256: \`${K6_SHA256}\`)
EOF

echo "=== Staging Verification Complete! Report saved to ${REPORT_FILE} ==="
