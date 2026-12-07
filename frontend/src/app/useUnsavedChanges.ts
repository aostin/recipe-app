import { useEffect, useRef } from 'react';
import { useBlocker } from 'react-router-dom';
import { useDevelopmentSession } from './DevelopmentSession';

export const DISCARD_MESSAGE = 'Hay cambios sin guardar. ¿Quieres salir y descartarlos? Si hay una petición en curso, puede haberse guardado en el servidor.';
/** One guard covers SPA history/links, actor changes and browser exit. No private persistence. */
export function useUnsavedChanges(pendingChanges: boolean) {
  const bypass = useRef(false);
  const current = useRef(pendingChanges);
  current.current = pendingChanges;
  const { registerExitGuard } = useDevelopmentSession();
  const blocker = useBlocker(() => current.current && !bypass.current);
  useEffect(() => {
    if (blocker.state === 'blocked') {
      if (window.confirm(DISCARD_MESSAGE)) blocker.proceed();
      else blocker.reset();
    }
  }, [blocker]);
  useEffect(() => registerExitGuard(() => !current.current || bypass.current || window.confirm(DISCARD_MESSAGE)), [registerExitGuard]);
  useEffect(() => {
    const prevent = (event: BeforeUnloadEvent) => {
      if (current.current && !bypass.current) { event.preventDefault(); event.returnValue = ''; }
    };
    window.addEventListener('beforeunload', prevent);
    return () => window.removeEventListener('beforeunload', prevent);
  }, []);
  return () => { bypass.current = true; };
}
