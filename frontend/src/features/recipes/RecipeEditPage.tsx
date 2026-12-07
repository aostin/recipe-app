import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useDevelopmentSession } from '../../app/DevelopmentSession';
import { DISCARD_MESSAGE, useUnsavedChanges } from '../../app/useUnsavedChanges';
import { confirmRecipe, getRecipe, RecipeApiError, updateRecipe, type RecipeDetail } from '../../shared/api/recipes';
import { Button } from '../../shared/components/Button';
import { Feedback } from '../../shared/components/Feedback';
import { Badge } from '../../shared/components/Panel';
import { editablePayload, editorForm, validateEditor, type EditorErrors, type EditorForm } from './editorValidation';
import { RecipeEditor } from './RecipeEditor';
import { RecipeError } from './RecipeError';

export function RecipeEditPage() {
  const { recipeId = '' } = useParams();
  // Route identity is part of component lifetime: a late GET/write cannot replace another recipe.
  return <RecipeEditSession key={recipeId} recipeId={recipeId} />;
}
function RecipeEditSession({recipeId}: {recipeId: string}) {
  const { session, isCurrent } = useDevelopmentSession();
  const [recipe, setRecipe] = useState<RecipeDetail | null>(null);
  const [form, setForm] = useState<EditorForm | null>(null);
  const [errors, setErrors] = useState<EditorErrors>({});
  const [error, setError] = useState<unknown>(null);
  const [loadError, setLoadError] = useState<unknown>(null);
  const [attempt, setAttempt] = useState(0);
  const [busy, setBusy] = useState(false);
  const [writeBlocked, setWriteBlocked] = useState(false);
  const request = useRef<AbortController | null>(null);
  const inFlight = useRef(false);
  const navigate = useNavigate();
  const dirty = Boolean(form && recipe && JSON.stringify(form) !== JSON.stringify(editorForm(recipe)));
  const allowExit = useUnsavedChanges(dirty || busy);
  useEffect(() => {
    const controller = new AbortController();
    request.current = controller;
    setRecipe(null); setForm(null); setLoadError(null); setError(null); setErrors({}); setWriteBlocked(false);
    if (session.actor) void getRecipe(session.actor, recipeId, controller.signal).then(result => {
      if (!controller.signal.aborted && isCurrent(session)) { setRecipe(result); setForm(editorForm(result)); }
    }).catch(failure => { if (!controller.signal.aborted && isCurrent(session)) setLoadError(failure); });
    return () => { controller.abort(); request.current?.abort(); };
  }, [recipeId, session, attempt]);
  function reload() {
    if (busy || (dirty && !window.confirm(DISCARD_MESSAGE))) return;
    setAttempt(value => value + 1);
  }
  async function save(confirm: boolean) {
    if (!session.actor || !recipe || !form || inFlight.current || writeBlocked) return;
    const invalid = validateEditor(form, confirm || recipe.lifecycle === 'SAVED');
    setErrors(invalid); setError(null);
    if (Object.keys(invalid).length) {
      requestAnimationFrame(() => document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus());
      return;
    }
    const controller = new AbortController();
    request.current = controller; inFlight.current = true; setBusy(true);
    try {
      const result = await (confirm ? confirmRecipe : updateRecipe)(session.actor, recipeId, editablePayload(form), recipe.etag, controller.signal);
      if (!controller.signal.aborted && isCurrent(session)) {
        allowExit();
        navigate(`/recipes/${encodeURIComponent(result.recipeId)}`, { replace: true });
      }
    } catch (failure) {
      if (!controller.signal.aborted && isCurrent(session)) {
        setError(failure);
        // A conflict needs a new ETag. An ambiguous write may already have committed.
        const definiteRejections = ['VALIDATION_ERROR', 'UNAUTHENTICATED', 'NOT_FOUND', 'PROFILE_REQUIRED', 'ACCOUNT_DELETING', 'ACCOUNT_INACTIVE'];
        if (!(failure instanceof RecipeApiError) || failure.kind !== 'problem' || !definiteRejections.includes(failure.problem?.code ?? '')) setWriteBlocked(true);
      }
    } finally {
      if (!controller.signal.aborted && isCurrent(session)) { inFlight.current = false; setBusy(false); }
    }
  }
  const submit = (event: FormEvent) => { event.preventDefault(); void save(false); };
  const conflict = error instanceof RecipeApiError && error.problem?.code === 'VERSION_CONFLICT';
  return <>
    <Link className="back-link" to={`/recipes/${encodeURIComponent(recipeId)}`}>← Volver a la receta</Link>
    <div className="page-intro"><span className="eyebrow">A TU MANERA</span><h1 id="page-heading" tabIndex={-1}>Editar receta</h1><p>Revisa, completa y conserva tu receta.</p>{recipe && <div className="badges"><Badge>{recipe.lifecycle === 'SAVED' ? 'Guardada' : 'Borrador'}</Badge><Badge muted>Privada</Badge></div>}</div>
    {!session.actor ? <Feedback title="Elige un usuario para editar">Selecciona el mismo usuario que creó la receta.</Feedback> : loadError ? <><RecipeError error={loadError} /><Button onClick={reload}>Volver a consultar</Button></> : !recipe || !form ? <Feedback title="Abriendo el editor…" /> : <form onSubmit={submit} noValidate aria-busy={busy} className="recipe-editor">
      <Feedback title={recipe.lifecycle === 'DRAFT' ? 'Puedes guardar un borrador incompleto' : 'Esta receta ya está guardada'}>{recipe.lifecycle === 'DRAFT' ? 'Para confirmar necesitas título, al menos un ingrediente y un paso completos. Confirmarla conserva su privacidad.' : 'Los cambios deben mantener el título, los ingredientes y la preparación completos.'}</Feedback>
      <RecipeEditor form={form} errors={errors} disabled={busy} onChange={setForm} />
      {Object.keys(errors).length > 0 && <Feedback tone="error" title="Revisa los campos indicados">{errors.form || 'La receta todavía no se ha enviado.'}</Feedback>}
      {error != null && (writeBlocked ? <Feedback tone="error" title={conflict ? 'La receta ha cambiado en otra sesión' : 'Resultado sin confirmar'}>{conflict ? 'Conservamos tus cambios aquí. Recarga la receta para obtener la versión actual antes de volver a guardar.' : 'La operación puede haberse guardado en el servidor. Conservamos el formulario y no reintentamos automáticamente. Recarga antes de continuar.'}</Feedback> : <RecipeError error={error} writing />)}
      <div className="editor-footer"><span aria-live="polite">{busy ? 'Guardando…' : dirty ? 'Cambios sin guardar' : 'Sin cambios pendientes'}</span><div className="editor-row-actions"><Button variant="secondary" disabled={busy} onClick={reload}>Recargar receta</Button><Button type="submit" disabled={busy || writeBlocked}>{busy ? 'Guardando…' : recipe.lifecycle === 'DRAFT' ? 'Guardar borrador' : 'Guardar cambios'}</Button>{recipe.lifecycle === 'DRAFT' && <Button disabled={busy || writeBlocked} onClick={() => void save(true)}>Confirmar receta</Button>}</div></div>
    </form>}
  </>;
}
