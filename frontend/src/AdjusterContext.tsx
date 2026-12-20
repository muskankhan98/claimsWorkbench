import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useQuery } from '@tanstack/react-query';
import { api, setActor } from './api';
import type { Adjuster } from './types';

interface Ctx {
  adjusters: Adjuster[];
  current?: Adjuster;
  select: (id: number) => void;
  loading: boolean;
  error: Error | null;
}

const AdjusterCtx = createContext<Ctx>({ adjusters: [], select: () => {}, loading: true, error: null });
export const useAdjuster = () => useContext(AdjusterCtx);

const KEY = 'workbench.adjusterId';
const readStored = (): number | undefined => {
  try { const v = localStorage.getItem(KEY); return v ? Number(v) : undefined; } catch { return undefined; }
};

/** "Who am I" selector standing in for real auth (see README gaps). */
export function AdjusterProvider({ children }: { children: ReactNode }) {
  const { data = [], isLoading, error } = useQuery({ queryKey: ['adjusters'], queryFn: api.adjusters, staleTime: Infinity });
  const [selectedId, setSelectedId] = useState<number | undefined>(readStored);

  const current = data.find((a) => a.id === selectedId) ?? data[0];

  useEffect(() => { if (current) setActor(current.name); }, [current]);

  const value = useMemo<Ctx>(() => ({
    adjusters: data,
    current,
    loading: isLoading,
    error: error as Error | null,
    select: (id) => {
      setSelectedId(id);
      try { localStorage.setItem(KEY, String(id)); } catch { /* storage unavailable: keep in memory only */ }
    },
  }), [data, current, isLoading, error]);

  return <AdjusterCtx.Provider value={value}>{children}</AdjusterCtx.Provider>;
}
