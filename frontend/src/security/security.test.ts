import { describe, expect, it } from 'vitest';
import { canAccessMfe, requiresStepUpMfa, type UserSession } from './entitlements';

describe('Stage 7: Security, Entitlements & Step-Up MFA', () => {
  it('enforces RBAC access per MFE module', () => {
    const readOnly: UserSession = {
      username: 'auditor',
      tenantId: 'T1',
      roles: ['READ_ONLY'],
      mfaVerified: false,
    };
    expect(canAccessMfe(readOnly, 'RISK')).toBe(true);
    expect(canAccessMfe(readOnly, 'ORDER')).toBe(false);
    expect(canAccessMfe(readOnly, 'AUDIT')).toBe(false);

    const trader: UserSession = {
      username: 'trader1',
      tenantId: 'T1',
      roles: ['TRADER'],
      mfaVerified: true,
    };
    expect(canAccessMfe(trader, 'ORDER')).toBe(true);
    expect(requiresStepUpMfa('ORDER', 'EXECUTE')).toBe(true);
    expect(requiresStepUpMfa('RISK', 'VIEW')).toBe(false);
  });
});
