import { Button } from '../../shared/components/Button';
import { FormField } from '../../shared/components/FormField';
import { Panel } from '../../shared/components/Panel';
import { blankIngredient, EDIT_LIMITS, type EditorErrors, type EditorForm, type IngredientInput } from './editorValidation';

type RowActions = { index: number; count: number; onRemove: () => void; onMove: (direction: -1 | 1) => void; kind: string };
function RowActions({ index, count, onRemove, onMove, kind }: RowActions) {
  return <div className="editor-row-actions"><Button variant="secondary" disabled={index === 0} onClick={() => onMove(-1)} aria-label={`Subir ${kind} ${index + 1}`}>↑ Subir</Button><Button variant="secondary" disabled={index === count - 1} onClick={() => onMove(1)} aria-label={`Bajar ${kind} ${index + 1}`}>↓ Bajar</Button><Button variant="secondary" onClick={onRemove} aria-label={`Eliminar ${kind} ${index + 1}`}>Eliminar</Button></div>;
}
export function IngredientRow({ item, index, count, errors, onChange, onRemove, onMove }: RowActions & { item: IngredientInput; errors: EditorErrors; onChange: (item: IngredientInput) => void }) {
  return <fieldset className="editor-row"><legend>Ingrediente {index + 1}</legend>
    <FormField label={`Ingrediente ${index + 1}`} hint="Texto libre, por ejemplo: 300 g de lentejas." error={errors[`ingredients.${index}.rawText`]}>{props => <input {...props} value={item.rawText} onChange={event => onChange({ ...item, rawText: event.target.value })} />}</FormField>
    <div className="field-grid"><FormField label={`Nombre · ingrediente ${index + 1}`} error={errors[`ingredients.${index}.name`]}>{props => <input {...props} value={item.name} onChange={event => onChange({ ...item, name: event.target.value })} />}</FormField>
      <FormField label={`Cantidad · ingrediente ${index + 1}`} error={errors[`ingredients.${index}.quantity`]}>{props => <input {...props} inputMode="decimal" value={item.quantity} onChange={event => onChange({ ...item, quantity: event.target.value })} />}</FormField></div>
    <div className="field-grid"><FormField label={`Unidad · ingrediente ${index + 1}`} error={errors[`ingredients.${index}.unit`]}>{props => <input {...props} value={item.unit} onChange={event => onChange({ ...item, unit: event.target.value })} />}</FormField>
      <FormField label={`Notas · ingrediente ${index + 1}`} error={errors[`ingredients.${index}.notes`]}>{props => <textarea {...props} rows={2} value={item.notes} onChange={event => onChange({ ...item, notes: event.target.value })} />}</FormField></div>
    <RowActions index={index} count={count} kind="ingrediente" onRemove={onRemove} onMove={onMove} />
  </fieldset>;
}
export function StepRow({ instruction, index, count, error, onChange, onRemove, onMove }: RowActions & { instruction: string; error?: string; onChange: (instruction: string) => void }) {
  return <fieldset className="editor-row"><legend>Paso {index + 1}</legend><FormField label={`Preparación · paso ${index + 1}`} error={error}>{props => <textarea {...props} rows={4} value={instruction} onChange={event => onChange(event.target.value)} />}</FormField><RowActions index={index} count={count} kind="paso" onRemove={onRemove} onMove={onMove} /></fieldset>;
}
function move<T>(items: T[], index: number, direction: -1 | 1) {
  const result = [...items];
  [result[index], result[index + direction]] = [result[index + direction], result[index]];
  return result;
}
export function RecipeEditor({ form, errors, disabled, onChange }: { form: EditorForm; errors: EditorErrors; disabled: boolean; onChange: (form: EditorForm) => void }) {
  const update = <K extends keyof EditorForm>(key: K, value: EditorForm[K]) => onChange({ ...form, [key]: value });
  return <fieldset className="form-fields editor-fields" disabled={disabled}><legend className="sr-only">Contenido editable de la receta</legend>
    <Panel><FormField label="Título de la receta" error={errors.title} hint="Puedes dejarlo pendiente en un borrador.">{props => <input {...props} value={form.title} onChange={event => update('title', event.target.value)} />}</FormField></Panel>
    <Panel><h2>Ingredientes</h2>{errors.ingredients && <p className="field__error" role="alert">{errors.ingredients}</p>}
      {!form.ingredients.length && <p>Añade los ingredientes cuando quieras. Se pueden guardar borradores incompletos.</p>}
      {form.ingredients.map((item, index) => <IngredientRow key={index} index={index} count={form.ingredients.length} kind="ingrediente" item={item} errors={errors} onChange={value => update('ingredients', form.ingredients.map((previous, position) => position === index ? value : previous))} onRemove={() => update('ingredients', form.ingredients.filter((_, position) => position !== index))} onMove={direction => update('ingredients', move(form.ingredients, index, direction))} />)}
      <Button variant="secondary" disabled={form.ingredients.length >= EDIT_LIMITS.rows} onClick={() => update('ingredients', [...form.ingredients, blankIngredient()])}>Añadir ingrediente</Button>
    </Panel>
    <Panel><h2>Preparación</h2>{errors.steps && <p className="field__error" role="alert">{errors.steps}</p>}
      {!form.steps.length && <p>Organiza la preparación en pasos.</p>}
      {form.steps.map((instruction, index) => <StepRow key={index} instruction={instruction} index={index} count={form.steps.length} kind="paso" error={errors[`steps.${index}`]} onChange={value => update('steps', form.steps.map((previous, position) => position === index ? value : previous))} onRemove={() => update('steps', form.steps.filter((_, position) => position !== index))} onMove={direction => update('steps', move(form.steps, index, direction))} />)}
      <Button variant="secondary" disabled={form.steps.length >= EDIT_LIMITS.rows} onClick={() => update('steps', [...form.steps, ''])}>Añadir paso</Button>
    </Panel>
    <Panel><h2>Procedencia</h2><FormField label="¿De dónde viene esta receta?">{props => <select {...props} value={form.sourceType} onChange={event => update('sourceType', event.target.value as EditorForm['sourceType'])}><option value="ORIGINAL">Es una receta propia</option><option value="EXTERNAL">Viene de otra fuente</option></select>}</FormField>
      <div className="provenance-fields"><FormField label="Enlace de la fuente" hint="Opcional. No descargamos el enlace." error={errors.sourceUrl}>{props => <input {...props} type="url" value={form.sourceUrl} onChange={event => update('sourceUrl', event.target.value)} />}</FormField><div className="field-grid"><FormField label="Nombre de la fuente" error={errors.sourceName}>{props => <input {...props} value={form.sourceName} onChange={event => update('sourceName', event.target.value)} />}</FormField><FormField label="Autor o autora" error={errors.sourceAuthor}>{props => <input {...props} value={form.sourceAuthor} onChange={event => update('sourceAuthor', event.target.value)} />}</FormField></div></div>
    </Panel>
  </fieldset>;
}
