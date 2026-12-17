export type Role = 'TRADER' | 'RISK_MANAGER' | 'COMPLIANCE_OFFICER' | 'READ_ONLY';

export interface UserSession {
  username: string;
  tenantId: string;
  roles: Role[];
  mfaVerified: boolean;
}

const MFE_ROLE_MATRIX: Record<string, Role[]> = {
  RISK: ['TRADER', 'RISK_MANAGER', 'COMPLIANCE_OFFICER', 'READ_ONLY'],
  PORT: ['TRADER', 'RISK_MANAGER', 'COMPLIANCE_OFFICER', 'READ_ONLY'],
  ORDER: ['TRADER'],
  BOOK: ['TRADER', 'RISK_MANAGER'],
  AUDIT: ['RISK_MANAGER', 'COMPLIANCE_OFFICER'],
  LEGACY: ['TRADER', 'RISK_MANAGER', 'COMPLIANCE_OFFICER'],
};

export function canAccessMfe(session: UserSession, mfeId: string): boolean {
  const allowedRoles = MFE_ROLE_MATRIX[mfeId.toUpperCase()];
  if (!allowedRoles) return false;
  return session.roles.some((r) => allowedRoles.includes(r));
}

export function requiresStepUpMfa(mfeId: string, action: 'VIEW' | 'EXECUTE' | 'KILL_SWITCH'): boolean {
  if (action === 'EXECUTE' || action === 'KILL_SWITCH') return true;
  return mfeId.toUpperCase() === 'ORDER';
}
