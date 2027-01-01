import { useQuery } from '@tanstack/react-query';
import type { FinOpsApiClient } from './client';

export function useSurveillanceAlerts(
  client: FinOpsApiClient,
  filters: Parameters<FinOpsApiClient['getSurveillanceAlerts']>[0] = {
    status: 'ALL',
    severity: 'ALL',
    assignee: '',
    instrumentType: 'ALL',
    page: 0,
    size: 10,
  }
) {
  return useQuery({
    queryKey: ['surveillance', 'alerts', filters],
    queryFn: () => client.getSurveillanceAlerts(filters),
  });
}

export function useExecutionOrders(client: FinOpsApiClient, filters?: Record<string, string>) {
  return useQuery({
    queryKey: ['execution', 'orders', filters],
    queryFn: () => client.getOrders(),
  });
}

export function usePositions(client: FinOpsApiClient) {
  return useQuery({
    queryKey: ['portfolio', 'positions'],
    queryFn: () => client.getPositions(),
  });
}
