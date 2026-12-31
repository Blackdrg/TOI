import React, { Suspense } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import type { FinOpsApiClient } from '../api/client';

import { SurveillanceAlertsView } from '../modules/surveillance/SurveillanceAlertsView';
import { ReconciliationWorkbench } from '../modules/reconciliation/ReconciliationWorkbench';
import { RiskMatrixView } from '../modules/risk/RiskMatrixView';
import { ExecutionWorkspace } from '../modules/execution/ExecutionWorkspace';
import { PortfolioWorkspace } from '../modules/portfolio/PortfolioWorkspace';
import { OverviewWorkspace } from '../modules/overview/OverviewWorkspace';
import { ResearchWorkspace } from '../modules/research/ResearchWorkspace';
import { OrderBookWorkspace } from '../modules/book/OrderBookWorkspace';
import { OrderTicketWorkspace } from '../modules/order/OrderTicketWorkspace';
import { ApprovalsWorkspace } from '../modules/approvals/ApprovalsWorkspace';
import { DataQualityWorkspace } from '../modules/dataquality/DataQualityWorkspace';
import { AuditWorkspace } from '../modules/audit/AuditWorkspace';

const QuantAnalyticsDashboard = React.lazy(() =>
  import('../charts/QuantAnalyticsDashboard').then((m) => ({ default: m.QuantAnalyticsDashboard }))
);
const NotebookPane = React.lazy(() =>
  import('../components/NotebookPane').then((m) => ({ default: m.NotebookPane }))
);

export interface AppRoutesProps {
  apiClient: FinOpsApiClient;
  username: string;
  ticker: string;
  mfaVerified: boolean;
  onVerifyMfa: (code: string) => void | Promise<void>;
}

export const ROUTE_PATHS = {
  overview: '/overview',
  surveillance: '/surveillance',
  reconciliation: '/reconciliation',
  riskVar: '/risk/var',
  riskMatrix: '/risk/matrix',
  execution: '/execution',
  portfolio: '/portfolio',
  quant: '/quant',
  dashboard: '/dashboard',
  book: '/book',
  order: '/order',
  approvals: '/approvals',
  dataQuality: '/data-quality',
  audit: '/audit',
  research: '/research',
  notebook: '/notebook',
} as const;

export const AppRoutes: React.FC<AppRoutesProps> = ({
  apiClient,
  username,
  ticker,
  mfaVerified,
  onVerifyMfa,
}) => {
  return (
    <Suspense fallback={<div style={{ padding: 24, color: 'var(--text-muted)' }}>Loading workspace...</div>}>
      <Routes>
        <Route path="/" element={<Navigate to={ROUTE_PATHS.overview} replace />} />
        <Route path={ROUTE_PATHS.overview} element={<OverviewWorkspace apiClient={apiClient} />} />
        <Route path={ROUTE_PATHS.surveillance} element={<SurveillanceAlertsView apiClient={apiClient} username={username} />} />
        <Route path={ROUTE_PATHS.reconciliation} element={<ReconciliationWorkbench apiClient={apiClient} username={username} />} />
        <Route path={ROUTE_PATHS.riskVar} element={<RiskMatrixView apiClient={apiClient} ticker={ticker} />} />
        <Route path={ROUTE_PATHS.riskMatrix} element={<RiskMatrixView apiClient={apiClient} ticker={ticker} />} />
        <Route path={ROUTE_PATHS.execution} element={<ExecutionWorkspace apiClient={apiClient} ticker={ticker} mfaVerified={mfaVerified} onVerifyMfa={onVerifyMfa} />} />
        <Route path={ROUTE_PATHS.portfolio} element={<PortfolioWorkspace apiClient={apiClient} ticker={ticker} />} />
        <Route path={ROUTE_PATHS.quant} element={<QuantAnalyticsDashboard ticker={ticker} />} />
        <Route path={ROUTE_PATHS.dashboard} element={<OverviewWorkspace apiClient={apiClient} />} />
        <Route path={ROUTE_PATHS.book} element={<OrderBookWorkspace apiClient={apiClient} ticker={ticker} />} />
        <Route path={ROUTE_PATHS.order} element={<OrderTicketWorkspace apiClient={apiClient} ticker={ticker} mfaVerified={mfaVerified} onVerifyMfa={onVerifyMfa} />} />
        <Route path={ROUTE_PATHS.approvals} element={<ApprovalsWorkspace apiClient={apiClient} username={username} />} />
        <Route path={ROUTE_PATHS.dataQuality} element={<DataQualityWorkspace apiClient={apiClient} />} />
        <Route path={ROUTE_PATHS.audit} element={<AuditWorkspace apiClient={apiClient} />} />
        <Route path={ROUTE_PATHS.research} element={<ResearchWorkspace apiClient={apiClient} ticker={ticker} />} />
        <Route path={ROUTE_PATHS.notebook} element={<NotebookPane />} />
        <Route path="*" element={<Navigate to={ROUTE_PATHS.overview} replace />} />
      </Routes>
    </Suspense>
  );
};
