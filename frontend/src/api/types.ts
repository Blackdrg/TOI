export interface PagedResponse<T> {
  items: T[];
  total: number;
  page: number;
  size: number;
}

export interface ApiError {
  code: string;
  message: string;
  fieldErrors?: Record<string, string>;
}

/**
 * B-09: Server alert statuses (never hardcoded UI-only strings)
 */
export const ALERT_STATUSES = [
  'UNDER_REVIEW',
  'ESCALATED_SAR',
  'DISMISSED_FALSE_POSITIVE',
  'CONFIRMED_ABUSE',
] as const;

export type AlertStatus = (typeof ALERT_STATUSES)[number];

/**
 * B-10: Server order statuses
 */
export const ORDER_STATUSES = [
  'NEW',
  'OPEN',
  'PARTIALLY_FILLED',
  'FILLED',
  'CANCELLED',
  'REJECTED',
] as const;

export type OrderStatus = (typeof ORDER_STATUSES)[number];
