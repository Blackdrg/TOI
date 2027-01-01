import type { MfeId } from './mfeRegistry';
import { ROUTE_PATHS } from '../app/routes';

export interface NavItem {
  id: string;
  label: string;
  path: string;
  mfeId: MfeId;
}

export interface NavGroup {
  id: string;
  label: string;
  items: NavItem[];
}

export const TOI_NAV_GROUPS: NavGroup[] = [
  {
    id: 'dashboard',
    label: 'Dashboard',
    items: [
      { id: 'overview', label: 'Overview', path: ROUTE_PATHS.overview, mfeId: 'OVERVIEW' },
    ],
  },
  {
    id: 'trading',
    label: 'Trading',
    items: [
      { id: 'blotter', label: 'Blotter', path: ROUTE_PATHS.execution, mfeId: 'EXECUTION' },
      { id: 'order', label: 'Order ticket', path: ROUTE_PATHS.order, mfeId: 'ORDER' },
      { id: 'depth', label: 'Depth', path: ROUTE_PATHS.book, mfeId: 'BOOK' },
      { id: 'charts', label: 'Charts', path: ROUTE_PATHS.quant, mfeId: 'QUANT' },
      { id: 'rfq', label: 'RFQ', path: ROUTE_PATHS.rfq, mfeId: 'RFQ' },
    ],
  },
  {
    id: 'portfolio',
    label: 'Portfolio',
    items: [
      { id: 'portfolios', label: 'Portfolios', path: ROUTE_PATHS.portfolio, mfeId: 'PORT' },
      { id: 'rebalance', label: 'Rebalance', path: ROUTE_PATHS.rebalance, mfeId: 'REBAL' },
    ],
  },
  {
    id: 'risk',
    label: 'Risk',
    items: [
      { id: 'var', label: 'VaR', path: ROUTE_PATHS.riskVar, mfeId: 'RISK' },
      { id: 'risk-matrix', label: 'Risk Matrix', path: ROUTE_PATHS.riskMatrix, mfeId: 'RISK_OPS' },
    ],
  },
  {
    id: 'operations',
    label: 'Operations',
    items: [
      { id: 'reconciliation', label: 'Reconciliation', path: ROUTE_PATHS.reconciliation, mfeId: 'RECONCILIATION' },
      { id: 'approvals', label: 'Approvals', path: ROUTE_PATHS.approvals, mfeId: 'APPROVALS' },
      { id: 'data-quality', label: 'Data quality', path: ROUTE_PATHS.dataQuality, mfeId: 'DATAQUALITY' },
    ],
  },
  {
    id: 'compliance',
    label: 'Compliance',
    items: [
      { id: 'alerts', label: 'Alerts', path: ROUTE_PATHS.surveillance, mfeId: 'SURVEILLANCE' },
      { id: 'audit', label: 'Audit', path: ROUTE_PATHS.audit, mfeId: 'AUDIT' },
    ],
  },
  {
    id: 'research',
    label: 'Research',
    items: [
      { id: 'research-ws', label: 'Research', path: ROUTE_PATHS.research, mfeId: 'RESEARCH' },
      { id: 'notebook', label: 'Notebook', path: ROUTE_PATHS.notebook, mfeId: 'NOTEBOOK' },
      { id: 'chat', label: 'IB Chat', path: ROUTE_PATHS.chat, mfeId: 'CHAT' },
      { id: 'news', label: 'News wire', path: ROUTE_PATHS.news, mfeId: 'NEWS' },
    ],
  },
];
