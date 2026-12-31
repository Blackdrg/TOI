export type MfeId =
  | 'RISK'
  | 'PORT'
  | 'ORDER'
  | 'BOOK'
  | 'AUDIT'
  | 'LEGACY'
  | 'QUANT'
  | 'OVERVIEW'
  | 'LEDGER'
  | 'DATAQUALITY'
  | 'RECONCILIATION'
  | 'RISK_OPS'
  | 'SURVEILLANCE'
  | 'EXECUTION'
  | 'APPROVALS'
  | 'NOTEBOOK'
  | 'REBAL'
  | 'RFQ'
  | 'CHAT'
  | 'NEWS'
  | 'RESEARCH';

export interface MfeDescriptor {
  id: MfeId;
  mnemonic: string;
  title: string;
  category: 'Analytics' | 'Execution' | 'Compliance' | 'Legacy';
  shortcut: string;
  description: string;
  sandboxed?: boolean;
}

export const MFE_REGISTRY: MfeDescriptor[] = [
  {
    id: 'RISK',
    mnemonic: 'RISK',
    title: 'Risk & VaR Matrix',
    category: 'Analytics',
    shortcut: 'Alt+1',
    description: 'Real-time portfolio VaR, Greeks, and stress-test attribution.',
  },
  {
    id: 'PORT',
    mnemonic: 'PORT',
    title: 'Portfolio & Positions',
    category: 'Analytics',
    shortcut: 'Alt+2',
    description: '100k-row virtualized holdings, P&L, and FDC3-linked exposure.',
  },
  {
    id: 'ORDER',
    mnemonic: 'ORDER',
    title: 'Order Ticket & EMS',
    category: 'Execution',
    shortcut: 'Alt+3',
    description: 'Low-latency order entry with Step-Up TOTP MFA & pre-trade checks.',
  },
  {
    id: 'BOOK',
    mnemonic: 'BOOK',
    title: 'Depth & Liquidity Book',
    category: 'Execution',
    shortcut: 'Alt+4',
    description: 'L2/L3 order book depth bars, spread, and venue routing.',
  },
  {
    id: 'AUDIT',
    mnemonic: 'AUDIT',
    title: 'Compliance & Audit Trail',
    category: 'Compliance',
    shortcut: 'Alt+5',
    description: 'Immutable command history, breach banners, and kill-switch status.',
  },
  {
    id: 'LEGACY',
    mnemonic: 'LEGACY',
    title: 'Sandboxed Legacy View',
    category: 'Legacy',
    shortcut: 'Alt+6',
    description: 'Isolated iframe/webview host for legacy Stage 0 screens.',
  },
  {
    id: 'QUANT',
    mnemonic: 'QUANT',
    title: 'Quant & Volatility Lab',
    category: 'Analytics',
    shortcut: 'Alt+7',
    description: 'Full suite of statistical, 3D IV surface, regime, and microstructure charts.',
  },
  {
    id: 'OVERVIEW',
    mnemonic: 'OVW',
    title: 'Operations Overview',
    category: 'Compliance',
    shortcut: 'Alt+8',
    description: 'Audit chain verification and execution kill-switch overview.',
  },
  {
    id: 'LEDGER',
    mnemonic: 'LDG',
    title: 'Bitemporal Ledger',
    category: 'Analytics',
    shortcut: 'Alt+9',
    description: 'Positions, FIFO cost basis, P&L, and CSV export.',
  },
  {
    id: 'DATAQUALITY',
    mnemonic: 'DQ',
    title: 'Data Quality & Conflicts',
    category: 'Compliance',
    shortcut: 'Shift+Alt+0',
    description: 'Data conflict review queue and symbol/outlier resolution.',
  },
  {
    id: 'RECONCILIATION',
    mnemonic: 'RECON',
    title: 'Reconciliation Exceptions',
    category: 'Compliance',
    shortcut: 'Shift+Alt+1',
    description: 'Trade, cash, and position reconciliation exception queue.',
  },
  {
    id: 'RISK_OPS',
    mnemonic: 'RISKOPS',
    title: 'Risk Stress & VaR',
    category: 'Analytics',
    shortcut: 'Shift+Alt+2',
    description: 'Standard stress suite and 99% VaR simulation.',
  },
  {
    id: 'SURVEILLANCE',
    mnemonic: 'SURV',
    title: 'Market Surveillance',
    category: 'Compliance',
    shortcut: 'Shift+Alt+3',
    description: 'Abuse detection alerts and regulatory reporting.',
  },
  {
    id: 'EXECUTION',
    mnemonic: 'EXEC',
    title: 'Execution & Kill Switch',
    category: 'Execution',
    shortcut: 'Shift+Alt+4',
    description: 'Order entry, pre-trade checks, and kill-switch control.',
  },
  {
    id: 'APPROVALS',
    mnemonic: 'APPR',
    title: 'Maker-Checker Approvals',
    category: 'Compliance',
    shortcut: 'Shift+Alt+5',
    description: 'Pending approval requests and dual-control sign-off.',
  },
  {
    id: 'NOTEBOOK',
    mnemonic: 'NB',
    title: 'Quant Notebook',
    category: 'Analytics',
    shortcut: 'Shift+Alt+6',
    description: 'Interactive Black-Scholes and Almgren-Chriss research cells.',
  },
  {
    id: 'REBAL',
    mnemonic: 'REBAL',
    title: 'Portfolio Rebalance & Optimizer',
    category: 'Analytics',
    shortcut: 'Shift+Alt+7',
    description: 'Target-weight rebalancing and portfolio optimization.',
  },
  {
    id: 'RFQ',
    mnemonic: 'RFQ',
    title: 'Request for Quote (RFQ)',
    category: 'Execution',
    shortcut: 'Shift+Alt+8',
    description: 'Multi-dealer RFQ quote solicitation and execution.',
  },
  {
    id: 'CHAT',
    mnemonic: 'CHAT',
    title: 'Encrypted IB Chat',
    category: 'Compliance',
    shortcut: 'Shift+Alt+9',
    description: 'End-to-end encrypted institutional messaging with audit archive.',
  },
  {
    id: 'NEWS',
    mnemonic: 'NEWS',
    title: 'News Wire & Screener',
    category: 'Analytics',
    shortcut: 'Ctrl+Alt+N',
    description: 'Aggregated market news wire, fundamentals, and equity screener.',
  },
  {
    id: 'RESEARCH',
    mnemonic: 'RESEARCH',
    title: 'Research Workspace',
    category: 'Analytics',
    shortcut: 'Ctrl+Alt+R',
    description: 'Instrument screener, company profile, agreements, tickets, and AI research.',
  },
];

export function getMfeByMnemonic(mnemonic: string): MfeDescriptor | undefined {
  return MFE_REGISTRY.find((m) => m.mnemonic === mnemonic.toUpperCase());
}
