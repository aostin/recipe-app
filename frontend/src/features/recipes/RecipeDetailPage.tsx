import { useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useDevelopmentSession } from '../../app/DevelopmentSession';
import { getRecipe, type RecipeDetail } from '../../shared/api/recipes';
import { Button } from '../../shared/components/Button';
import { EmptyState, Feedback } from '../../shared/components/Feedback';
import { Icon } from '../../shared/components/Icon';
import { Badge, Panel } from '../../shared/components/Panel';
import { RecipeError } from './RecipeError';
import { RecipeLookup } from './RecipeLookup';

type Result = { id: string; recipe?: RecipeDetail; error?: unknown };
export function RecipeDetailPage() {
  const { recipeId = '' } = useParams();
  const { session, isCurrent } = useDevelopmentSession();
  const [result, setResult] = useState<Result | null>(null);
  const [attempt, setAttempt] = useState(0);
  const generation = useRef(0);
  useEffect(() => {
    const current = ++generation.current;
    const controller = new AbortController();
    setResult(null);
    if (session.actor && import.meta.env.DEV) {
      getRecipe(session.actor, recipeId, controller.signal).then(
        recipe => { if (!controller.signal.aborted && generation.current === current && isCurrent(session)) setResult({ id: recipeId, recipe }); },
        error => { if (!controller.signal.aborted && generation.current === current && isCurrent(session)) setResult({ id: recipeId, error }); },
      );
    }
    return () => { ++generation.current; controller.abort(); };
    // Session revision remounts this view; callback identity is not a request dependency.
  }, [recipeId, session, attempt]);
  const visible = result?.id === recipeId ? result : null;
  const recipe = visible?.recipe;
  return <>
    <Link className="back-link" to="/recipes/new">← Volver a nuevo borrador</Link>
    <div className="page-intro detail-intro"><span className="eyebrow">EN TU CUADERNO</span><h1 id="page-heading" tabIndex={-1}>{recipe ? recipe.title || 'Borrador sin título' : 'Tu borrador privado'}</h1><p>Un comienzo que merece conservarse.</p>{recipe && <div className="badges"><Badge>Borrador</Badge><Badge muted><Icon name="lock" /> Privada</Badge></div>}</div>
    {!session.actor ? <Feedback title="Elige un usuario para abrir el borrador">Selecciona un usuario de desarrollo en la cabecera.</Feedback>
      : !visible ? <Feedback title="Abriendo tu borrador…">Estamos consultando la receta.</Feedback>
      : visible.error != null ? <div className="error-state"><RecipeError error={visible.error} /><Button variant="secondary" onClick={() => setAttempt(value => value + 1)}>Volver a consultar</Button></div>
      : recipe && <div className="workspace">
        <div className="detail-sections">
          <Feedback title="Borrador creado con un parser simulado">En esta versión local solo se obtiene el título. Todavía no se interpretan los ingredientes ni la preparación.</Feedback>
          <Panel aria-labelledby="ingredients-heading"><div className="panel-heading"><span className="section-number">01</span><h2 id="ingredients-heading">Ingredientes</h2><span className="item-count">{recipe.ingredients.length}</span></div>{recipe.ingredients.length ? <ul className="ingredients-list">{recipe.ingredients.map((item, index) => <li key={index}><Icon name="check" /><div><span>{item.name ? [item.quantity, item.unit, item.name].filter(value => value !== undefined && value !== '').join(' ') : item.rawText}</span>{item.notes && <small>{item.notes}</small>}</div></li>)}</ul> : <EmptyState title="Aún no hay ingredientes">El parser local no extrae ingredientes del texto.</EmptyState>}</Panel>
          <Panel aria-labelledby="steps-heading"><div className="panel-heading"><span className="section-number">02</span><h2 id="steps-heading">Preparación</h2></div>{recipe.steps.length ? <ol className="steps-list">{recipe.steps.map(step => <li key={step.order}><span>{step.order}</span><p>{step.instruction}</p></li>)}</ol> : <EmptyState title="La preparación está por llegar">El parser local no extrae los pasos de la receta.</EmptyState>}</Panel>
        </div>
        <aside className="side-column" aria-label="Procedencia y acceso a borradores">
          <Panel className="provenance-panel" aria-labelledby="provenance-heading"><span className="eyebrow">CADA RECETA TIENE SU HISTORIA</span><h2 id="provenance-heading">De dónde viene</h2><dl className="metadata"><div><dt>Procedencia</dt><dd>{recipe.provenance.type === 'ORIGINAL' ? 'Receta propia' : 'Fuente externa'}</dd></div>{recipe.provenance.sourceName && <div><dt>Fuente</dt><dd>{recipe.provenance.sourceName}</dd></div>}{recipe.provenance.sourceAuthor && <div><dt>Autoría</dt><dd>{recipe.provenance.sourceAuthor}</dd></div>}{recipe.provenance.sourceUrl && <div><dt>Enlace de origen</dt><dd className="source-url">{recipe.provenance.sourceUrl}</dd></div>}<div><dt>Identificador</dt><dd className="recipe-id">{recipe.recipeId}</dd></div></dl><p className="small-note">Conserva la URL de esta página para volver al borrador. Necesitarás seleccionar el mismo usuario local.</p></Panel>
          <Panel className="lookup-panel"><h2>Abrir otro borrador</h2><RecipeLookup /></Panel>
        </aside>
      </div>}
  </>;
}
