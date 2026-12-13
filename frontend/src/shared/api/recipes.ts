export type RecipeView = 'DRAFT' | 'PRIVATE';
export type DevActor = 'dev-user-a' | 'dev-user-b';
export type RecipeSource = { type: 'ORIGINAL' | 'EXTERNAL'; sourceUrl?: string; sourceName?: string; sourceAuthor?: string };
export type CreateRecipeRequest = { text: string; source: RecipeSource };
export type RecipeCardData = {
  recipeId: string; title: string; lifecycle: 'DRAFT' | 'SAVED'; visibility: 'PRIVATE';
  sourceType: 'ORIGINAL' | 'EXTERNAL'; sourceName?: string; createdAt: string; updatedAt: string;
};
export type RecipeListPageData = { items: RecipeCardData[]; nextCursor: string | null };
const DEFAULT_RECIPE_PAGE_SIZE = 20;
export type RecipeDetail = {
  etag: string; recipeId: string; ownerId: string; lifecycle: 'DRAFT' | 'SAVED'; visibility: 'PRIVATE'; title: string;
  ingredients: { rawText: string; name?: string; quantity?: number; unit?: string; notes?: string }[];
  steps: { order: number; instruction: string }[];
  provenance: RecipeSource; createdAt: string; updatedAt: string; version: number; contentRevision: number;
};
export type EditableRecipe = Pick<RecipeDetail, 'title' | 'ingredients' | 'steps' | 'provenance'>;
type Problem = { code: string; traceId?: string };
export class RecipeApiError extends Error {
  constructor(public kind: 'problem' | 'transport' | 'response' | 'unavailable', public problem?: Problem) { super(kind); }
}
const object = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null;
const optionalText = (value: unknown) => value === undefined || typeof value === 'string';
function isRecipe(value: unknown): value is Omit<RecipeDetail, 'etag'> {
  if (!object(value) || !object(value.provenance)) return false;
  return ['recipeId', 'ownerId', 'title', 'createdAt', 'updatedAt'].every(key => typeof value[key] === 'string')
    && Boolean(value.recipeId) && (value.lifecycle === 'DRAFT' || value.lifecycle === 'SAVED') && value.visibility === 'PRIVATE'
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
async function requestJSON(url: string, actor: DevActor, signal: AbortSignal, payload?: CreateRecipeRequest | EditableRecipe, method = payload ? 'POST' : 'GET', etag?: string): Promise<{body: unknown; etag: string | null}> {
  if (!import.meta.env.DEV) throw new RecipeApiError('unavailable');
  let response: Response;
  try {
    response = await fetch(url, {
      method, signal, cache: 'no-store',
      headers: { 'X-Dev-User': actor, ...(payload ? { 'Content-Type': 'application/json' } : {}), ...(etag ? { 'If-Match': etag } : {}) },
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
  if (response.status !== (url.endsWith('/from-text') && method === 'POST' ? 201 : 200)) throw new RecipeApiError('response');
  return {body, etag: response.headers.get('ETag')};
}
async function request(path: string, actor: DevActor, signal: AbortSignal, payload?: CreateRecipeRequest | EditableRecipe, method?: string, etag?: string): Promise<RecipeDetail> {
  const {body, etag: receivedEtag} = await requestJSON(`/api/v1/me/recipes/${path}`, actor, signal, payload, method, etag);
  if (!isRecipe(body) || body.ownerId !== actor || !receivedEtag || !/^"[1-9][0-9]*"$/.test(receivedEtag)) throw new RecipeApiError('response');
  return { ...body, etag: receivedEtag };
}
export const createRecipe = (actor: DevActor, payload: CreateRecipeRequest, signal: AbortSignal) => request('from-text', actor, signal, payload);
export const getRecipe = (actor: DevActor, id: string, signal: AbortSignal) => request(encodeURIComponent(id), actor, signal);

export const updateRecipe = (actor: DevActor, id: string, payload: EditableRecipe, etag: string, signal: AbortSignal) => request(encodeURIComponent(id), actor, signal, payload, 'PUT', etag);
export const confirmRecipe = (actor: DevActor, id: string, payload: EditableRecipe, etag: string, signal: AbortSignal) => request(`${encodeURIComponent(id)}/confirm`, actor, signal, payload, 'POST', etag);

function isCard(value: unknown): value is RecipeCardData {
  return object(value) && typeof value.recipeId === 'string' && value.recipeId.trim().length > 0
    && typeof value.title === 'string' && (value.lifecycle === 'DRAFT' || value.lifecycle === 'SAVED') && value.visibility === 'PRIVATE'
    && (value.sourceType === 'ORIGINAL' || value.sourceType === 'EXTERNAL') && optionalText(value.sourceName)
    && typeof value.createdAt === 'string' && Number.isFinite(Date.parse(value.createdAt))
    && typeof value.updatedAt === 'string' && Number.isFinite(Date.parse(value.updatedAt));
}

export async function listRecipes(actor: DevActor, cursor: string | null, signal: AbortSignal, view: RecipeView = 'DRAFT'): Promise<RecipeListPageData> {
  const parameters = new URLSearchParams({ view, limit: String(DEFAULT_RECIPE_PAGE_SIZE) });
  if (cursor !== null) parameters.set('cursor', cursor);
  const {body} = await requestJSON(`/api/v1/me/recipes?${parameters}`, actor, signal);
  if (!object(body) || !Array.isArray(body.items) || body.items.length > DEFAULT_RECIPE_PAGE_SIZE
      || !body.items.every(item => isCard(item) && item.lifecycle === (view === 'DRAFT' ? 'DRAFT' : 'SAVED')) || !(body.nextCursor === null || typeof body.nextCursor === 'string'
        && body.nextCursor.length <= 2048 && /^[A-Za-z0-9_-]+$/.test(body.nextCursor))
      || cursor !== null && body.nextCursor === cursor) throw new RecipeApiError('response');
  return { items: body.items, nextCursor: body.nextCursor };
}
