import './tokens.css';
export * from './webComponents';
export * from './components/layout';
export * from './components/navigation';
export * from './components/dataGrid';
export * from './components/inputs';
export * from './components/charts';
export * from './components/overlays';
export * from './components/primitives';
export * from './components/StageDComponents';

export const COMPONENT_CATALOG: readonly string[] = [
  // Layout & Windowing (9)
  'TerminalShell', 'PanelFrame', 'SplitPane', 'HairlineDivider', 'ToolbarStrip',
  'StatusFooter', 'DrawerPane', 'ModalOverlay', 'BannerAlert',
  // Navigation & Mnemonics (8)
  'CommandInput', 'CarouselTabBar', 'BreadcrumbTrail', 'AppLauncherGrid',
  'MnemonicBadge', 'Fdc3ChannelDot', 'ContextPill', 'ShortcutHint',
  // Data Display & High-Density Grids (10)
  'HighDensityGrid', 'ObliqueHeaderCell', 'TabularNumber', 'PriceTickCell',
  'DeltaBadge', 'KeyValueRow', 'AuditHashBadge', 'StaleDataBadge', 'EmptyState', 'SkeletonRow',
  // Inputs & Order Tickets (10)
  'TerminalButton', 'TickerInput', 'NumericStepper', 'SideToggle', 'OrderTypeSelect',
  'DensitySwitcher', 'ThemeSwitcher', 'SearchFilterInput', 'MfaCodeInput', 'ShockSlider',
  // Charts & Financial Visualizations (8)
  'SparklineChart', 'CandlestickMini', 'DepthBar', 'VarWaterfall',
  'ExposureHeatmap', 'LatencyHistogram', 'DrawdownArea', 'RiskGauge',
  // Feedback, Risk & Compliance Overlays (7)
  'BreachBanner', 'KillSwitchBadge', 'ApprovalStatusChip', 'SimulationWaterMark',
  'ToastNotice', 'ConfirmActionDialog', 'TooltipBox'
];
