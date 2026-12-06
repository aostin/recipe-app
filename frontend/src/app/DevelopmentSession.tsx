import { createContext, useContext, useRef, useState, type ReactNode } from 'react';
import type { DevActor } from '../shared/api/recipes';

export type { DevActor } from '../shared/api/recipes';
export type Session = { actor: DevActor | null; revision: number };
type SessionContext = {
  session: Session;
  selectActor: (actor: DevActor | null) => void;
  isCurrent: (session: Session) => boolean;
};
const Context = createContext<SessionContext | null>(null);

export function DevelopmentSession({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session>({ actor: null, revision: 0 });
  const current = useRef(session);
  function selectActor(actor: DevActor | null) {
    const next = { actor: import.meta.env.DEV ? actor : null, revision: current.current.revision + 1 };
    // Invalidate before React commits: a resolved promise may outlive AbortController.
    current.current = next;
    setSession(next);
  }
  return <Context.Provider value={{ session, selectActor, isCurrent: (candidate) => current.current === candidate }}>{children}</Context.Provider>;
}
export function useDevelopmentSession() {
  const context = useContext(Context);
  if (!context) throw new Error('DevelopmentSession provider is required');
  return context;
}
