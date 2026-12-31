/**
 * Generated from backend OpenAPI description (/v3/api-docs).
 * Re-generate via: npm run codegen:api
 */
export interface components {
  schemas: {
    AuthLoginRequest: {
      username: string;
      password: string;
    };
    AuthLoginResponse: {
      token: string;
      expiresInSeconds: number;
      username: string;
      roles: string[];
      tenantId: string;
      mfaEnrolled: boolean;
      passwordChangeRequired: boolean;
      mfaSecretConfirmed: boolean;
    };
    OrderRequest: {
      clientOrderId: string;
      instrumentId: string;
      side: 'BUY' | 'SELL';
      quantity: number;
      limitPrice?: number;
      orderType: 'MARKET' | 'LIMIT' | 'STOP' | 'STOP_LIMIT';
      tif: 'DAY' | 'GTC' | 'IOC' | 'FOK';
    };
    OrderResponse: {
      orderId: string;
      clientOrderId: string;
      instrumentId: string;
      side: 'BUY' | 'SELL';
      quantity: number;
      filledQuantity?: number;
      limitPrice?: number;
      state: string;
    };
    SurveillanceAlert: {
      alertId: string;
      type: string;
      instrumentId: string;
      traderId: string;
      severity: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
      status: 'OPEN' | 'IN_REVIEW' | 'ESCALATED' | 'CLOSED';
      assignee?: string;
      closingDate?: string;
      createdAt: string;
    };
  };
}
