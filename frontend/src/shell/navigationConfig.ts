import type { MfeId } from './mfeRegistry';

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
      { id: 'overview', label: 'Overview', path: '/overview', mfeId: 'OVERVIEW' },
    ],
  },
  {
    id: 'trading',
    label: 'Trading',
    items: [
      { id: 'blotter', label: 'Blotter', path: '/trading/blotter', mfeId: 'EXECUTION' },
      { id: 'order', label: 'Order ticket', path: '/trading/order', mfeId: 'ORDER' },
      { id: 'depth', label: 'Depth', path: '/trading/depth', mfeId: 'BOOK' },
      { id: 'charts', label: 'Charts', path: '/trading/charts', mfeId: 'QUANT' },
      { id: 'rfq', label: 'RFQ', path: '/trading/rfq', mfeId: 'RFQ' },
    ],
  },
  {
    id: 'portfolio',
    label: 'Portfolio',
    items: [
      { id: 'portfolios', label: 'Portfolios', path: '/portfolio/portfolios', mfeId: 'PORT' },
      { id: 'rebalance', label: 'Rebalance', path: '/portfolio/rebalance', mfeId: 'REBAL' },
    ],
  },
  {
    id: 'risk',
    label: 'Risk',
    items: [
      { id: 'var', label: 'VaR', path: '/risk/var', mfeId: 'RISK' },
      { id: 'risk-ops', label: 'Risk Ops', path: '/risk/ops', mfeId: 'RISK_OPS' },
    ],
  },
  {
    id: 'operations',
    label: 'Operations',
    items: [
      { id: 'reconciliation', label: 'Reconciliation', path: '/ops/reconciliation', mfeId: 'RECONCILIATION' },
      { id: 'approvals', label: 'Approvals', path: '/ops/approvals', mfeId: 'APPROVALS' },
      { id: 'data-quality', label: 'Data quality', path: '/ops/data-quality', mfeId: 'DATAQUALITY' },
      { id: 'ledger', label: 'Ledger', path: '/ops/ledger', mfeId: 'LEDGER' },
    ],
  },
  {
    id: 'compliance',
    label: 'Compliance',
    items: [
      { id: 'alerts', label: 'Alerts', path: '/compliance/alerts', mfeId: 'SURVEILLANCE' },
      { id: 'audit', label: 'Audit', path: '/compliance/audit', mfeId: 'AUDIT' },
    ],
  },
  {
    id: 'research',
    label: 'Research',
    items: [
      { id: 'research-ws', label: 'Research', path: '/research/workspace', mfeId: 'RESEARCH' },
      { id: 'notebook', label: 'Notebook', path: '/research/notebook', mfeId: 'NOTEBOOK' },
      { id: 'chat', label: 'IB Chat', path: '/research/chat', mfeId: 'CHAT' },
      { id: 'news', label: 'News wire', path: '/research/news', mfeId: 'NEWS' },
    ],
  },
];
