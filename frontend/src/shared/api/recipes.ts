export type DevActor = 'dev-user-a' | 'dev-user-b';
export type RecipeSource = { type: 'ORIGINAL' | 'EXTERNAL'; sourceUrl?: string; sourceName?: string; sourceAuthor?: string };
export type CreateRecipeRequest = { text: string; source: RecipeSource };
export type RecipeDetail = {
  recipeId: string; ownerId: string; lifecycle: 'DRAFT'; visibility: 'PRIVATE'; title: string;
  ingredients: { rawText: string; name?: string; quantity?: number; unit?: string; notes?: string }[];
  steps: { order: number; instruction: string }[];
  provenance: RecipeSource; createdAt: string; updatedAt: string; version: number; contentRevision: number;
};
type Problem = { code: string; traceId?: string };
export class RecipeApiError extends Error {
  constructor(public kind: 'problem' | 'transport' | 'response' | 'unavailable', public problem?: Problem) { super(kind); }
}
const object = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null;
const optionalText = (value: unknown) => value === undefined || typeof value === 'string';
function isRecipe(value: unknown): value is RecipeDetail {
  if (!object(value) || !object(value.provenance)) return false;
  return ['recipeId', 'ownerId', 'title', 'createdAt', 'updatedAt'].every(key => typeof value[key] === 'string')
    && Boolean(value.recipeId) && value.lifecycle === 'DRAFT' && value.visibility === 'PRIVATE'
    && Number.isInteger(value.version) && Number(value.version) > 0
    && Number.isInteger(value.contentRevision) && Number(value.contentRevision) > 0
    && (value.provenance.type === 'ORIGINAL' || value.provenance.type === 'EXTERNAL')
    && ['sourceUrl', 'sourceName', 'sourceAuthor'].every(key => optionalText((value.provenance as Record<string, unknown>)[key]))
    && Array.isArray(value.ingredients) && value.ingredients.every(item => object(item) && typeof item.rawText === 'string'
      && ['name', 'unit', 'notes'].every(key => optionalText(item[key]))
      && (item.quantity === undefined || (typeof item.quantity === 'number' && Number.isFinite(item.quantity))))
    && Array.isArray(value.steps) && value.steps.every(item => object(item) && Number.isInteger(item.order)
      && Number(item.order) > 0 && typeof item.instruction === 'string');
}
async function request(path: string, actor: DevActor, signal: AbortSignal, payload?: CreateRecipeRequest): Promise<RecipeDetail> {
  if (!import.meta.env.DEV) throw new RecipeApiError('unavailable');
  let response: Response;
  try {
    response = await fetch(`/api/v1/me/recipes/${path}`, {
      method: payload ? 'POST' : 'GET', signal, cache: 'no-store',
      headers: { 'X-Dev-User': actor, ...(payload ? { 'Content-Type': 'application/json' } : {}) },
      ...(payload ? { body: JSON.stringify(payload) } : {}),
    });
  } catch (error) {
    if (signal.aborted) throw error;
    throw new RecipeApiError('transport');
  }
  let body: unknown;
  try { body = await response.json(); }
  catch { throw new RecipeApiError('response'); }
  if (!response.ok) {
    if (object(body) && typeof body.code === 'string') {
      throw new RecipeApiError('problem', { code: body.code, traceId: typeof body.traceId === 'string' ? body.traceId : undefined });
    }
    throw new RecipeApiError('response');
  }
  if (response.status !== (payload ? 201 : 200) || !isRecipe(body) || body.ownerId !== actor) throw new RecipeApiError('response');
  return body;
}
export const createRecipe = (actor: DevActor, payload: CreateRecipeRequest, signal: AbortSignal) => request('from-text', actor, signal, payload);
export const getRecipe = (actor: DevActor, id: string, signal: AbortSignal) => request(encodeURIComponent(id), actor, signal);
