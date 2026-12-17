export type CopilotProvider = 'self-hosted' | 'external-api' | 'local-deterministic';

export interface CopilotConfig {
  provider: CopilotProvider;
  endpoint?: string;
  model?: string;
}

export interface CopilotResponse {
  provider: CopilotProvider;
  summary: string;
  suggestedCommand?: string;
}

export async function queryCopilot(
  prompt: string,
  config: CopilotConfig = { provider: 'local-deterministic' }
): Promise<CopilotResponse> {
  const normalized = prompt.trim().toLowerCase();

  if (config.provider === 'local-deterministic' || !config.endpoint) {
    if (normalized.includes('risk') || normalized.includes('var')) {
      return {
        provider: config.provider,
        summary: 'NVDA 99% VaR is -$18,400. Use `NVDA RISK` or adjust the Eq Shock slider.',
        suggestedCommand: 'NVDA RISK',
      };
    }
    if (normalized.includes('order') || normalized.includes('buy') || normalized.includes('sell')) {
      return {
        provider: config.provider,
        summary: 'Order routing requires Step-Up TOTP MFA and passes pre-trade collar checks.',
        suggestedCommand: 'NVDA ORDER',
      };
    }
    return {
      provider: config.provider,
      summary: 'Ready. Try `NVDA RISK`, `AAPL ORDER`, `LPAD`, or `APPS`.',
      suggestedCommand: 'LPAD',
    };
  }

  const res = await fetch(config.endpoint, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ model: config.model, prompt }),
  });
  if (!res.ok) {
    throw new Error(`Copilot provider error: ${res.status}`);
  }
  const data = (await res.json()) as { summary?: string; suggestedCommand?: string };
  return {
    provider: config.provider,
    summary: data.summary ?? '',
    suggestedCommand: data.suggestedCommand,
  };
}
