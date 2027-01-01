import React, { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import type { FinOpsApiClient } from '../api/client';

export interface SafetyContextValue {
  killSwitchActive: boolean;
  setKillSwitchActive: (active: boolean) => void;
}

const SafetyContext = createContext<SafetyContextValue>({
  killSwitchActive: false,
  setKillSwitchActive: () => {},
});

export const SafetyProvider: React.FC<{
  apiClient: FinOpsApiClient;
  children: ReactNode;
}> = ({ apiClient, children }) => {
  const [killSwitchActive, setKillSwitchActive] = useState(false);

  useEffect(() => {
    let cancelled = false;
    apiClient
      .getKillSwitchStatus()
      .then((res) => {
        if (!cancelled && typeof res?.killSwitchActive === 'boolean') {
          setKillSwitchActive(res.killSwitchActive);
        }
      })
      .catch(() => {
        // Keep current state if status endpoint is unreachable
      });
    return () => {
      cancelled = true;
    };
  }, [apiClient]);

  return (
    <SafetyContext.Provider value={{ killSwitchActive, setKillSwitchActive }}>
      {children}
    </SafetyContext.Provider>
  );
};

export function useSafetyContext(): SafetyContextValue {
  return useContext(SafetyContext);
}
