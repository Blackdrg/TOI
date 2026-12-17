export interface ParsedCommand {
  raw: string;
  context?: string;
  mnemonic: string;
  params: string[];
}

const KNOWN_MNEMONICS = new Set([
  'RISK',
  'PORT',
  'ORDER',
  'BOOK',
  'AUDIT',
  'LEGACY',
  'LPAD',
  'APPS',
  'COPILOT',
  'WHATIF',
  'THEME',
  'DENSITY',
  'LAYOUT',
  'MFA',
]);

/**
 * Parses `<CONTEXT> <MNEMONIC> <PARAMS> <GO>` or `<MNEMONIC> <PARAMS>` into structured form.
 */
export function parseCommand(input: string): ParsedCommand | null {
  const trimmed = input.trim();
  if (!trimmed) return null;

  const tokens = trimmed.split(/\s+/);
  const upper = tokens.map((t) => t.toUpperCase());

  if (KNOWN_MNEMONICS.has(upper[0])) {
    return {
      raw: trimmed,
      mnemonic: upper[0],
      params: tokens.slice(1),
    };
  }

  if (upper.length >= 2 && KNOWN_MNEMONICS.has(upper[1])) {
    return {
      raw: trimmed,
      context: upper[0],
      mnemonic: upper[1],
      params: tokens.slice(2),
    };
  }

  // Fallback: treat single ticker/symbol as RISK context update
  return {
    raw: trimmed,
    context: upper[0],
    mnemonic: 'RISK',
    params: tokens.slice(1),
  };
}
