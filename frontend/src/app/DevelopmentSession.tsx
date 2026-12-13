import { createContext, useCallback, useContext, useRef, useState, type ReactNode } from 'react';
import type { DevActor } from '../shared/api/recipes';

export type { DevActor } from '../shared/api/recipes';
export type Session = { actor: DevActor | null; revision: number };
type SessionContext = {
  session: Session;
  selectActor: (actor: DevActor | null) => void;
  registerExitGuard: (guard: () => boolean) => () => void;
  isCurrent: (session: Session) => boolean;
};
const Context = createContext<SessionContext | null>(null);

export function DevelopmentSession({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session>({ actor: null, revision: 0 });
  const current = useRef(session);
  const exitGuard = useRef<(() => boolean) | null>(null);
  const registerExitGuard = useCallback((guard: () => boolean) => {
    exitGuard.current = guard;
    return () => { if (exitGuard.current === guard) exitGuard.current = null; };
  }, []);
  function selectActor(actor: DevActor | null) {
    if (actor === current.current.actor || exitGuard.current && !exitGuard.current()) return;
    const next = { actor: import.meta.env.DEV ? actor : null, revision: current.current.revision + 1 };
    // Invalidate before React commits: a resolved promise may outlive AbortController.
    current.current = next;
    setSession(next);
  }
  return <Context.Provider value={{ session, selectActor, registerExitGuard, isCurrent: (candidate) => current.current === candidate }}>{children}</Context.Provider>;
}
export function useDevelopmentSession() {
  const context = useContext(Context);
  if (!context) throw new Error('DevelopmentSession provider is required');
  return context;
}
