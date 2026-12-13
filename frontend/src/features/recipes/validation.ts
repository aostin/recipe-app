import type { CreateRecipeRequest, RecipeSource } from '../../shared/api/recipes';

// Transport limits mirror OpenAPI. The backend remains their authoritative owner.
export const INPUT_LIMITS = { text: 20_000, sourceUrl: 2_048, sourceName: 200, sourceAuthor: 200 } as const;
export const codePointLength = (text: string) => Array.from(text).length;
export type RecipeForm = { text: string; sourceType: RecipeSource['type']; sourceUrl: string; sourceName: string; sourceAuthor: string };
export type FormErrors = Partial<Record<keyof RecipeForm, string>>;
export const emptyForm: RecipeForm = { text: '', sourceType: 'ORIGINAL', sourceUrl: '', sourceName: '', sourceAuthor: '' };
// Java String.isBlank uses Character.isWhitespace, which excludes NBSP and includes U+001C–001F.
const javaBlank = /^[\u0009-\u000D\u001C-\u0020\u1680\u2000-\u2006\u2008-\u200A\u2028\u2029\u205F\u3000]*$/u;
export const isJavaBlank = (value: string) => javaBlank.test(value);
export function validateForm(form: RecipeForm): FormErrors {
  const errors: FormErrors = {};
  if (javaBlank.test(form.text)) errors.text = 'Pega el texto de una receta para empezar.';
  else if (codePointLength(form.text) > INPUT_LIMITS.text) errors.text = 'El texto supera el límite de 20.000 caracteres Unicode.';
  if (form.sourceType === 'EXTERNAL') {
    for (const field of ['sourceUrl', 'sourceName', 'sourceAuthor'] as const) {
      if (codePointLength(form[field].trim()) > INPUT_LIMITS[field]) errors[field] = `Máximo ${INPUT_LIMITS[field].toLocaleString('es-ES')} caracteres Unicode.`;
    }
    if (form.sourceUrl.trim() && !/^https?:\/\/[^\s/]+/u.test(form.sourceUrl.trim())) errors.sourceUrl = 'Usa una URL que empiece por http:// o https://.';
  }
  return errors;
}
export function toRequest(form: RecipeForm): CreateRecipeRequest {
  const source: RecipeSource = { type: form.sourceType };
  if (form.sourceType === 'EXTERNAL') {
    for (const field of ['sourceUrl', 'sourceName', 'sourceAuthor'] as const) {
      const value = form[field].trim();
      if (value) source[field] = value;
    }
  }
  return { text: form.text, source };
}
