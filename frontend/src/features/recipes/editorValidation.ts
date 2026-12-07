import type { EditableRecipe, RecipeDetail } from '../../shared/api/recipes';
import { codePointLength, INPUT_LIMITS, isJavaBlank, type RecipeForm } from './validation';

// Contract input limits; authoritative invariants remain in the API/domain.
export const EDIT_LIMITS = { title: 200, rows: 100, rawText: 2048, name: 200, unit: 100, notes: 2000, instruction: 4000, totalBytes: 65536 } as const;
export type IngredientInput = { rawText: string; name: string; quantity: string; unit: string; notes: string };
export type EditorForm = { title: string; ingredients: IngredientInput[]; steps: string[]; sourceType: RecipeForm['sourceType']; sourceUrl: string; sourceName: string; sourceAuthor: string };
export type EditorErrors = Record<string, string>;
export const blankIngredient = (): IngredientInput => ({ rawText: '', name: '', quantity: '', unit: '', notes: '' });
export function editorForm(recipe: RecipeDetail): EditorForm {
  return { title: recipe.title, ingredients: recipe.ingredients.map(item => ({ rawText: item.rawText, name: item.name ?? '', quantity: item.quantity === undefined ? '' : String(item.quantity), unit: item.unit ?? '', notes: item.notes ?? '' })), steps: recipe.steps.map(item => item.instruction), sourceType: recipe.provenance.type, sourceUrl: recipe.provenance.sourceUrl ?? '', sourceName: recipe.provenance.sourceName ?? '', sourceAuthor: recipe.provenance.sourceAuthor ?? '' };
}
export function editablePayload(form: EditorForm): EditableRecipe {
  return { title: form.title, ingredients: form.ingredients.map(item => ({ rawText: item.rawText, ...(!isJavaBlank(item.name) ? { name: item.name } : {}), ...(item.quantity.trim() ? { quantity: Number(item.quantity) } : {}), ...(!isJavaBlank(item.unit) ? { unit: item.unit } : {}), ...(!isJavaBlank(item.notes) ? { notes: item.notes } : {}) })), steps: form.steps.map((instruction, index) => ({ order: index + 1, instruction })), provenance: {type: form.sourceType, ...Object.fromEntries((['sourceUrl', 'sourceName', 'sourceAuthor'] as const).filter(key => !isJavaBlank(form[key])).map(key => [key, form[key]]))} };
}
export function validateEditor(form: EditorForm, complete: boolean): EditorErrors {
  const errors: EditorErrors = {};
  if (codePointLength(form.title) > EDIT_LIMITS.title) errors.title = 'Máximo 200 caracteres Unicode.';
  if (complete && isJavaBlank(form.title)) errors.title = 'Escribe un título para confirmar la receta.';
  if (form.ingredients.length > EDIT_LIMITS.rows || form.steps.length > EDIT_LIMITS.rows) errors.form = 'Máximo 100 ingredientes y 100 pasos.';
  if (complete && !form.ingredients.length) errors.ingredients = 'Añade al menos un ingrediente.';
  if (complete && !form.steps.length) errors.steps = 'Añade al menos un paso.';
  form.ingredients.forEach((item, index) => {
    for (const field of ['rawText', 'name', 'unit', 'notes'] as const) {
      if ((field === 'rawText' || !isJavaBlank(item[field])) && codePointLength(item[field]) > EDIT_LIMITS[field]) errors[`ingredients.${index}.${field}`] = `Máximo ${EDIT_LIMITS[field]} caracteres Unicode.`;
    }
    if (complete && isJavaBlank(item.rawText) && isJavaBlank(item.name)) errors[`ingredients.${index}.rawText`] = 'Escribe el ingrediente o su nombre.';
    // Keep the string until validation. Never coerce blank to zero or round input.
    const quantity = item.quantity.trim();
    if (quantity && (!/^\d+(?:\.\d{1,3})?$/.test(quantity) || Number(quantity) <= 0 || Number(quantity) > 999999.999)) errors[`ingredients.${index}.quantity`] = 'Usa una cantidad mayor que 0, hasta 999999.999 y con un máximo de 3 decimales (punto).';
  });
  form.steps.forEach((step, index) => {
    if (codePointLength(step) > EDIT_LIMITS.instruction) errors[`steps.${index}`] = 'Máximo 4.000 caracteres Unicode.';
    else if (complete && isJavaBlank(step)) errors[`steps.${index}`] = 'Escribe la preparación de este paso.';
  });
  for (const key of ['sourceUrl', 'sourceName', 'sourceAuthor'] as const) {
    if (!isJavaBlank(form[key]) && codePointLength(form[key]) > INPUT_LIMITS[key]) errors[key] = `Máximo ${INPUT_LIMITS[key]} caracteres Unicode.`;
  }
  if (!isJavaBlank(form.sourceUrl) && (!/^https?:\/\/[^\s/]+/iu.test(form.sourceUrl) || /\s/u.test(form.sourceUrl))) errors.sourceUrl = 'Usa una URL http:// o https:// sin espacios.';
  const payload = editablePayload(form);
  const texts = [payload.title, ...payload.ingredients.flatMap(item => [item.rawText, item.name ?? '', item.unit ?? '', item.notes ?? '']), ...payload.steps.map(item => item.instruction), payload.provenance.type, payload.provenance.sourceUrl ?? '', payload.provenance.sourceName ?? '', payload.provenance.sourceAuthor ?? ''];
  if (new TextEncoder().encode(texts.join('')).byteLength > EDIT_LIMITS.totalBytes) errors.form = 'El contenido editable supera 65.536 bytes UTF-8. Reduce el texto.';
  return errors;
}
