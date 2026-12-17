export type MfeId = 'RISK' | 'PORT' | 'ORDER' | 'BOOK' | 'AUDIT' | 'LEGACY';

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
    sandboxed: true,
  },
];

export function getMfeByMnemonic(mnemonic: string): MfeDescriptor | undefined {
  return MFE_REGISTRY.find((m) => m.mnemonic === mnemonic.toUpperCase());
}
