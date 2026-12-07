import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useDevelopmentSession } from '../../app/DevelopmentSession';
import { listRecipes, type RecipeCardData, type RecipeView } from '../../shared/api/recipes';
import { Button } from '../../shared/components/Button';
import { EmptyState, Feedback } from '../../shared/components/Feedback';
import { Icon } from '../../shared/components/Icon';
import { Panel } from '../../shared/components/Panel';
import { RecipeCard } from './RecipeCard';
import { RecipeError } from './RecipeError';

type Action = 'initial' | 'more' | 'refresh';
type ListState = {
  revision: number; items: RecipeCardData[]; nextCursor: string | null; loaded: boolean;
  pending: Action | null; error: unknown; failedAction: Action | null;
};
const empty = (revision: number): ListState => ({ revision, items: [], nextCursor: null, loaded: false, pending: null, error: null, failedAction: null });
function merge(existing: RecipeCardData[], incoming: RecipeCardData[]) {
  const recipes = new Map(existing.map(recipe => [recipe.recipeId, recipe]));
  for (const recipe of incoming) recipes.set(recipe.recipeId, recipe);
  return [...recipes.values()];
}

export function RecipeListPage() {
  const [parameters] = useSearchParams();
  const view: RecipeView = parameters.get('view') === 'PRIVATE' ? 'PRIVATE' : 'DRAFT';
  return <RecipeList key={view} view={view} />;
}
function RecipeList({view}: {view: RecipeView}) {
  const saved = view === 'PRIVATE';
  const { session, isCurrent } = useDevelopmentSession();
  const [state, setState] = useState(() => empty(session.revision));
  const stateRef = useRef(state);
  const active = useRef<{ action: Action; controller: AbortController } | null>(null);
  const generation = useRef(0);
  const isCurrentRef = useRef(isCurrent);
  isCurrentRef.current = isCurrent;
  const publish = useCallback((next: ListState) => { stateRef.current = next; setState(next); }, []);

  const load = useCallback((action: Action) => {
    if (!session.actor || !import.meta.env.DEV) return;
    const previous = stateRef.current.revision === session.revision ? stateRef.current : empty(session.revision);
    if (action === 'more' && (active.current || !previous.loaded || previous.nextCursor === null)) return;
    if (active.current && !(action === 'refresh' && active.current.action === 'more')) return;
    active.current?.controller.abort();
    const controller = new AbortController();
    const request = ++generation.current;
    active.current = { action, controller };
    publish({ ...(action === 'initial' ? empty(session.revision) : previous), pending: action, error: null, failedAction: null });
    const current = () => generation.current === request && !controller.signal.aborted && isCurrentRef.current(session);
    void listRecipes(session.actor, action === 'more' ? previous.nextCursor : null, controller.signal, view).then(page => {
      if (!current()) return;
      active.current = null;
      publish({ revision: session.revision, items: merge(action === 'more' ? previous.items : [], page.items),
        nextCursor: page.nextCursor, loaded: true, pending: null, error: null, failedAction: null });
    }).catch((error: unknown) => {
      if (!current()) return;
      active.current = null;
      publish({ ...stateRef.current, pending: null, error, failedAction: action });
    });
  }, [publish, session, view]);

  useEffect(() => {
    publish(empty(session.revision));
    if (session.actor) load('initial');
    return () => { ++generation.current; active.current?.controller.abort(); active.current = null; };
  }, [load, publish, session]);

  const visible = state.revision === session.revision ? state : empty(session.revision);
  const busy = visible.pending !== null;
  return (
    <div className="recipe-list-page">
      <header className="recipe-list-hero">
        <div><span className="eyebrow">TU RECETARIO PRIVADO</span><h1 id="page-heading" tabIndex={-1}>Mis recetas</h1>
          <p>Las recetas que quieres conservar.<br />Un poco de inspiración para tu próxima comida.</p></div>
        <Link className="button button--primary" to="/recipes/new"><Icon name="plus" /> Nuevo borrador</Link>
      </header>
      {!session.actor ? <Panel><EmptyState title="Elige un usuario de prueba">Selecciona un usuario en la cabecera para ver sus recetas privadas.</EmptyState></Panel> : <>
        <div className="recipe-list-toolbar">
          <div className="recipe-list-toolbar__summary"><nav className="recipe-tabs" aria-label="Estado de las recetas"><Link to="/recipes" aria-current={!saved ? 'page' : undefined}>Borradores</Link><Link to="/recipes?view=PRIVATE" aria-current={saved ? 'page' : undefined}>Guardadas</Link></nav>
            {visible.loaded && <span className="recipe-list-count" aria-live="polite">{visible.items.length} {saved ? (visible.items.length === 1 ? 'receta guardada cargada' : 'recetas guardadas cargadas') : (visible.items.length === 1 ? 'borrador cargado' : 'borradores cargados')}</span>}</div>
          <Button variant="secondary" disabled={visible.pending === 'initial' || visible.pending === 'refresh'} onClick={() => load('refresh')}>{visible.pending === 'refresh' ? 'Actualizando…' : 'Actualizar'}</Button>
        </div>
        <p className="recipe-list-hint">Los cambios recientes pueden tardar en aparecer. Pulsa «Actualizar» para consultar de nuevo.</p>
        <section className="recipe-list-results" aria-labelledby="recipe-results-heading" aria-busy={busy}>
          <h2 id="recipe-results-heading" className="sr-only">{saved ? 'Tus recetas guardadas privadas' : 'Tus borradores privados'}</h2>
          {visible.pending === 'initial' && <Feedback title={saved ? "Cargando tus recetas guardadas…" : "Cargando tus borradores…"} />}
          {visible.pending === 'refresh' && <Feedback title={saved ? "Actualizando tus recetas guardadas…" : "Actualizando tus borradores…"} />}
          {visible.error != null && <div className="recipe-list-error"><RecipeError error={visible.error} listing />
            {!visible.loaded && <Button variant="secondary" disabled={busy} onClick={() => load('initial')}>Reintentar</Button>}
          </div>}
          {visible.loaded && !visible.items.length && (visible.nextCursor === null ?
            <Panel className="recipe-list-empty"><EmptyState title={saved ? "Todavía no tienes recetas guardadas" : "Todavía no tienes borradores"}>{saved ? 'Completa y confirma un borrador para verlo aquí.' : 'Pega el texto de una receta y empieza tu cuaderno privado.'}</EmptyState>
              <Link className="button button--primary" to="/recipes/new">Crear mi primer borrador <Icon name="arrow" /></Link></Panel> :
            <Feedback title="Todavía no hay resultados en este tramo">Puedes seguir cargando para buscar más recetas.</Feedback>)}
          {visible.items.length > 0 && <ul className="recipe-list-grid">{visible.items.map(recipe => <li key={recipe.recipeId}><RecipeCard recipe={recipe} /></li>)}</ul>}
          {visible.loaded && visible.nextCursor !== null && <div className="recipe-list-pagination">
            <Button variant="secondary" disabled={busy} onClick={() => load('more')}>{visible.pending === 'more' ? 'Cargando más…' : visible.failedAction === 'more' ? 'Reintentar carga' : 'Cargar más'}</Button>
            {visible.pending === 'more' && <span className="sr-only" role="status">Cargando más recetas…</span>}
          </div>}
        </section>
      </>}
    </div>
  );
}
