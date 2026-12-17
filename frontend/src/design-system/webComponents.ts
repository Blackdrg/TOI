/**
 * Tokenized multi-framework Web Component primitives (<fin-panel>, <fin-tabular>, <fin-badge>).
 * Safe to call multiple times; idempotent registration in CustomElementRegistry.
 */
class FinPanelElement extends HTMLElement {
  connectedCallback(): void {
    this.style.display = 'flex';
    this.style.flexDirection = 'column';
    this.style.background = 'var(--fin-bg, #090b0e)';
    this.style.border = '1px solid var(--fin-border, #232b36)';
  }
}

class FinTabularElement extends HTMLElement {
  connectedCallback(): void {
    this.classList.add('fin-tabular');
  }
}

class FinBadgeElement extends HTMLElement {
  connectedCallback(): void {
    this.style.display = 'inline-flex';
    this.style.alignItems = 'center';
    this.style.padding = '1px 6px';
    this.style.fontFamily = 'var(--fin-font-mono)';
    this.style.fontSize = '10px';
    this.style.border = '1px solid var(--fin-border, #232b36)';
  }
}

export function registerFinOpsWebComponents(): void {
  if (typeof customElements === 'undefined') return;
  if (!customElements.get('fin-panel')) customElements.define('fin-panel', FinPanelElement);
  if (!customElements.get('fin-tabular')) customElements.define('fin-tabular', FinTabularElement);
  if (!customElements.get('fin-badge')) customElements.define('fin-badge', FinBadgeElement);
}
