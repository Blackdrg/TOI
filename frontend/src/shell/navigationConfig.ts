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
      { id: 'widgets', label: 'My widgets', path: '/widgets', mfeId: 'OVERVIEW' },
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
      { id: 'watchlists', label: 'Watchlists', path: '/portfolio/watchlists', mfeId: 'PORT' },
      { id: 'rebalance', label: 'Rebalance', path: '/portfolio/rebalance', mfeId: 'PORT' },
      { id: 'simulate', label: 'Simulate trade', path: '/portfolio/simulate', mfeId: 'PORT' },
      { id: 'strategies', label: 'Strategies', path: '/portfolio/strategies', mfeId: 'PORT' },
    ],
  },
  {
    id: 'risk',
    label: 'Risk',
    items: [
      { id: 'var', label: 'VaR', path: '/risk/var', mfeId: 'RISK' },
      { id: 'risk-matrix', label: 'Risk matrix', path: '/risk/matrix', mfeId: 'RISK' },
      { id: 'risk-model', label: 'Risk model', path: '/risk/model', mfeId: 'RISK' },
      { id: 'stress', label: 'Stress', path: '/risk/stress', mfeId: 'RISK' },
      { id: 'what-if', label: 'What-if', path: '/risk/what-if', mfeId: 'RISK' },
      { id: 'liquidity', label: 'Liquidity', path: '/risk/liquidity', mfeId: 'RISK' },
    ],
  },
  {
    id: 'operations',
    label: 'Operations',
    items: [
      { id: 'reconciliation', label: 'Reconciliation', path: '/ops/reconciliation', mfeId: 'RECONCILIATION' },
      { id: 'settlement', label: 'Settlement', path: '/ops/settlement', mfeId: 'RECONCILIATION' },
      { id: 'approvals', label: 'Approvals', path: '/ops/approvals', mfeId: 'APPROVALS' },
      { id: 'data-quality', label: 'Data quality', path: '/ops/data-quality', mfeId: 'DATAQUALITY' },
      { id: 'ledger', label: 'Ledger', path: '/ops/ledger', mfeId: 'LEDGER' },
      { id: 'agreements', label: 'Agreements', path: '/ops/agreements', mfeId: 'LEDGER' },
      { id: 'tickets', label: 'Tickets', path: '/ops/tickets', mfeId: 'LEDGER' },
    ],
  },
  {
    id: 'compliance',
    label: 'Compliance',
    items: [
      { id: 'alerts', label: 'Alerts', path: '/compliance/alerts', mfeId: 'SURVEILLANCE' },
      { id: 'designer', label: 'Investigation designer', path: '/compliance/designer', mfeId: 'SURVEILLANCE' },
      { id: 'audit', label: 'Audit', path: '/compliance/audit', mfeId: 'AUDIT' },
      { id: 'reports', label: 'Reports', path: '/compliance/reports', mfeId: 'AUDIT' },
    ],
  },
  {
    id: 'research',
    label: 'Research',
    items: [
      { id: 'stock-profile', label: 'Stock profile', path: '/research/profile', mfeId: 'QUANT' },
      { id: 'screeners', label: 'Screeners', path: '/research/screeners', mfeId: 'PORT' },
      { id: 'market-intel', label: 'Market intelligence', path: '/research/intel', mfeId: 'OVERVIEW' },
      { id: 'notebook', label: 'Notebook', path: '/research/notebook', mfeId: 'NOTEBOOK' },
      { id: 'blog', label: 'Blog', path: '/research/blog', mfeId: 'OVERVIEW' },
    ],
  },
];
