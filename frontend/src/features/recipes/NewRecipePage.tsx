import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useDevelopmentSession } from '../../app/DevelopmentSession';
import { createRecipe } from '../../shared/api/recipes';
import { Button } from '../../shared/components/Button';
import { Feedback } from '../../shared/components/Feedback';
import { FormField } from '../../shared/components/FormField';
import { Icon } from '../../shared/components/Icon';
import { Panel } from '../../shared/components/Panel';
import { RecipeError } from './RecipeError';
import { RecipeLookup } from './RecipeLookup';
import { codePointLength, emptyForm, INPUT_LIMITS, toRequest, validateForm, type FormErrors, type RecipeForm } from './validation';

export function NewRecipePage() {
  const { session, isCurrent } = useDevelopmentSession();
  const [form, setForm] = useState<RecipeForm>(emptyForm);
  const [errors, setErrors] = useState<FormErrors>({});
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);
  const inFlight = useRef(false);
  const controller = useRef<AbortController | null>(null);
  const navigate = useNavigate();
  useEffect(() => () => controller.current?.abort(), []);
  const update = (key: keyof RecipeForm, value: string) => setForm(current => ({ ...current, [key]: value }));
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!session.actor || !import.meta.env.DEV || inFlight.current) return;
    const invalid = validateForm(form);
    setErrors(invalid);
    setError(null);
    if (Object.keys(invalid).length) {
      requestAnimationFrame(() => document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus());
      return;
    }
    inFlight.current = true;
    setBusy(true);
    const request = new AbortController();
    controller.current = request;
    try {
      const recipe = await createRecipe(session.actor, toRequest(form), request.signal);
      if (isCurrent(session) && !request.signal.aborted) navigate(`/recipes/${encodeURIComponent(recipe.recipeId)}/edit`);
    } catch (failure) {
      if (isCurrent(session) && !request.signal.aborted) setError(failure);
    } finally {
      if (isCurrent(session) && !request.signal.aborted) { inFlight.current = false; setBusy(false); }
    }
  }
  return <>
    <Link className="back-link" to="/recipes">← Volver a mis recetas</Link>
    <div className="page-intro"><span className="eyebrow">UN LUGAR PARA TUS RECETAS</span><h1 id="page-heading" tabIndex={-1}>Todo empieza con<br /><em>una buena receta.</em></h1><p>Pega esa receta que quieres conservar.<br className="desktop-break" /> Nosotros le hacemos un hueco en tu cuaderno.</p></div>
    <div className="workspace">
      <Panel className="recipe-form-panel" aria-labelledby="new-recipe-title">
        <div className="panel-heading"><span className="section-number">01</span><div><h2 id="new-recipe-title">Nuevo borrador</h2><p>Tu receta, tal como la tienes.</p></div><Icon name="book" /></div>
        <form onSubmit={submit} noValidate aria-busy={busy}>
          <fieldset disabled={busy || !session.actor} className="form-fields">
            <legend className="sr-only">Texto y procedencia de la receta</legend>
            <FormField label="Texto de la receta" required hint="Incluye el título en la primera línea, seguido de los ingredientes y la preparación." error={errors.text} meta={`${codePointLength(form.text).toLocaleString('es-ES')} / ${INPUT_LIMITS.text.toLocaleString('es-ES')}`}>
              {props => <textarea {...props} name="text" rows={10} value={form.text} onChange={event => update('text', event.target.value)} placeholder={'Por ejemplo: Lentejas de casa\n\n300 g de lentejas\n1 zanahoria\n\nCocer a fuego lento con las verduras…'} required />}
            </FormField>
            <div className="form-divider" />
            <FormField label="¿De dónde viene esta receta?" hint="Conservamos su procedencia desde el primer borrador.">
              {props => <select {...props} value={form.sourceType} onChange={event => update('sourceType', event.target.value)}><option value="ORIGINAL">Es una receta propia</option><option value="EXTERNAL">Viene de otra fuente</option></select>}
            </FormField>
            {form.sourceType === 'EXTERNAL' && <div className="provenance-fields">
              <FormField label="Enlace de la fuente" hint="Opcional mientras sea un borrador. No descargamos el enlace." error={errors.sourceUrl}>{props => <input {...props} type="url" value={form.sourceUrl} onChange={event => update('sourceUrl', event.target.value)} placeholder="https://…" />}</FormField>
              <div className="field-grid">
                <FormField label="Nombre de la fuente" error={errors.sourceName}>{props => <input {...props} value={form.sourceName} onChange={event => update('sourceName', event.target.value)} placeholder="Libro, web o publicación" />}</FormField>
                <FormField label="Autor o autora" error={errors.sourceAuthor}>{props => <input {...props} value={form.sourceAuthor} onChange={event => update('sourceAuthor', event.target.value)} placeholder="Nombre, si lo conoces" />}</FormField>
              </div>
            </div>}
          </fieldset>
          {Object.keys(errors).length > 0 && <Feedback tone="error" title="Revisa los campos indicados">El borrador todavía no se ha enviado.</Feedback>}
          {error != null && <RecipeError error={error} creating />}
          {busy && <Feedback title="Creando tu borrador…">Espera un momento antes de continuar.</Feedback>}
          <div className="form-footer"><span><Icon name="lock" /> Solo para ti, desde el principio</span><Button type="submit" disabled={busy || !session.actor || !import.meta.env.DEV}>{busy ? 'Creando…' : 'Crear borrador'}<Icon name="arrow" /></Button></div>
        </form>
      </Panel>
      <aside className="side-column" aria-label="Ayuda y acceso a borradores">
        <Panel className="note-panel"><span className="note-illustration"><Icon name="leaf" /></span><span className="eyebrow">SIN PRISA, A TU MANERA</span><h2>Una receta no tiene<br />que estar perfecta.</h2><p>Empieza por conservarla como borrador privado. Podrás volver a consultarla con su enlace.</p><div className="note-rule" /><p className="small-note"><strong>Sobre esta versión local</strong><br />El parser simulado toma la primera línea como título. Los ingredientes y pasos quedan vacíos. A continuación podrás revisarlos, completarlos y confirmar la receta.</p></Panel>
        <Panel className="lookup-panel"><h2>¿Ya tienes un borrador?</h2><RecipeLookup /></Panel>
      </aside>
    </div>
  </>;
}
