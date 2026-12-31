import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { api } from '../services/api';
import { useAuth } from './useAuth';
import type { StoreSettingsDto } from '../types';

interface StoreSettingsContextValue {
  settings: StoreSettingsDto | null;
  reloadSettings: () => Promise<void>;
}

const StoreSettingsContext = createContext<StoreSettingsContextValue>({
  settings: null,
  reloadSettings: async () => {},
});

export const StoreSettingsProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { user } = useAuth();
  const [settings, setSettings] = useState<StoreSettingsDto | null>(null);

  const reloadSettings = useCallback(async () => {
    if (!user) {
      setSettings(null);
      return;
    }
    try {
      const res = await api.get<StoreSettingsDto>('/store/settings');
      setSettings(res.data);
    } catch {
      // handled silently
    }
  }, [user]);

  useEffect(() => {
    reloadSettings();
  }, [reloadSettings]);

  return (
    <StoreSettingsContext.Provider value={{ settings, reloadSettings }}>
      {children}
    </StoreSettingsContext.Provider>
  );
};

export function useStoreSettings() {
  return useContext(StoreSettingsContext);
}
