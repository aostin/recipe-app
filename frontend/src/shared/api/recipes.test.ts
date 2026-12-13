import { afterEach, describe, expect, it, vi } from 'vitest';
import { createRecipe, getRecipe, listRecipes, RecipeApiError } from './recipes';
import { recipeFixture } from '../../test/recipeFixture';

afterEach(() => { vi.unstubAllGlobals(); vi.unstubAllEnvs(); });
describe('recipe HTTP boundary', () => {
  it('uses the relative API, no-store, an actor and only contract fields', async () => {
    const fetch = vi.fn().mockResolvedValue(new Response(JSON.stringify(recipeFixture), { status: 201, headers: { ETag: '"1"' } }));
    vi.stubGlobal('fetch', fetch);
    const signal = new AbortController().signal;
    const payload = { text: 'Lentejas', source: { type: 'ORIGINAL' as const } };
    await expect(createRecipe('dev-user-a', payload, signal)).resolves.toEqual(recipeFixture);
    expect(fetch).toHaveBeenCalledExactlyOnceWith('/api/v1/me/recipes/from-text', {
      method: 'POST', cache: 'no-store', signal,
      headers: { 'X-Dev-User': 'dev-user-a', 'Content-Type': 'application/json' }, body: JSON.stringify(payload),
    });
  });
  it('encodes an opaque identifier without turning it into another path or query', async () => {
    const fetch = vi.fn().mockResolvedValue(new Response(JSON.stringify(recipeFixture), { status: 200, headers: { ETag: '"1"' } }));
    vi.stubGlobal('fetch', fetch);
    await getRecipe('dev-user-a', 'id/with?query#fragment', new AbortController().signal);
    expect(fetch.mock.calls[0][0]).toBe('/api/v1/me/recipes/id%2Fwith%3Fquery%23fragment');
  });
  it('decodes Problem codes and trace IDs without exposing arbitrary response details', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ code: 'NOT_FOUND', traceId: 'trace-1', detail: 'internal secret' }), { status: 404 })));
    await expect(getRecipe('dev-user-a', 'missing', new AbortController().signal)).rejects.toMatchObject({ kind: 'problem', problem: { code: 'NOT_FOUND', traceId: 'trace-1' } });
  });
  it('rejects malformed or cross-user success responses', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(new Response('<html>proxy failure</html>'))
      .mockResolvedValueOnce(new Response(JSON.stringify({ ...recipeFixture, ownerId: 'dev-user-b' }))));
    await expect(getRecipe('dev-user-a', 'recipe-1', new AbortController().signal)).rejects.toMatchObject({ kind: 'response' });
    await expect(getRecipe('dev-user-a', 'recipe-1', new AbortController().signal)).rejects.toMatchObject({ kind: 'response' });
  });
  it('never retries a transport failure', async () => {
    const fetch = vi.fn().mockRejectedValue(new TypeError('network'));
    vi.stubGlobal('fetch', fetch);
    await expect(createRecipe('dev-user-a', { text: 'Sopa', source: { type: 'ORIGINAL' } }, new AbortController().signal)).rejects.toBeInstanceOf(RecipeApiError);
    expect(fetch).toHaveBeenCalledTimes(1);
  });
  it('does not coerce a malformed provenance type into a valid enum', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ ...recipeFixture, provenance: { type: ['ORIGINAL'] } }))));
    await expect(getRecipe('dev-user-a', 'recipe-1', new AbortController().signal)).rejects.toMatchObject({ kind: 'response' });
  });
  it('disables private API use in production builds', async () => {
    vi.stubEnv('DEV', false);
    const fetch = vi.fn();
    vi.stubGlobal('fetch', fetch);
    await expect(getRecipe('dev-user-a', 'recipe-1', new AbortController().signal)).rejects.toMatchObject({ kind: 'unavailable' });
    expect(fetch).not.toHaveBeenCalled();
  });
  it('lists only through the actor-scoped endpoint with opaque cursor encoding', async () => {
    const fetch = vi.fn().mockResolvedValue(new Response(JSON.stringify({ items: [], nextCursor: null })));
    vi.stubGlobal('fetch', fetch);
    await listRecipes('dev-user-a', 'opaque_next', new AbortController().signal);
    expect(fetch.mock.calls[0][0]).toBe('/api/v1/me/recipes?view=DRAFT&limit=20&cursor=opaque_next');
    expect(fetch.mock.calls[0][1]).toMatchObject({ method: 'GET', cache: 'no-store', headers: { 'X-Dev-User': 'dev-user-a' } });
  });
  it('rejects malformed or repeated list continuations instead of looping', async () => {
    const fetch = vi.fn().mockResolvedValueOnce(new Response(JSON.stringify({ items: [], nextCursor: 'same' })))
      .mockResolvedValueOnce(new Response(JSON.stringify({ items: [{ recipeId: 'x' }], nextCursor: null })))
      .mockResolvedValueOnce(new Response(JSON.stringify({ items: [], nextCursor: '' })));
    vi.stubGlobal('fetch', fetch);
    for (const cursor of ['same', null, null]) {
      await expect(listRecipes('dev-user-a', cursor, new AbortController().signal)).rejects.toMatchObject({ kind: 'response' });
    }
  });
});

describe('conditional recipe commands', () => {
  it('retains the response ETag and sends that exact header without deriving it from version', async () => {
    const { updateRecipe } = await import('./recipes');
    const fetch = vi.fn().mockResolvedValueOnce(new Response(JSON.stringify(recipeFixture), {headers: {ETag: '"17"'}}))
      .mockResolvedValueOnce(new Response(JSON.stringify({...recipeFixture, lifecycle: 'SAVED', version: 18}), {headers: {ETag: '"18"'}}));
    vi.stubGlobal('fetch', fetch);
    const loaded = await getRecipe('dev-user-a', 'recipe-1', new AbortController().signal);
    expect(loaded.etag).toBe('"17"');
    const payload = {title: loaded.title, ingredients: [], steps: [], provenance: loaded.provenance};
    await expect(updateRecipe('dev-user-a', loaded.recipeId, payload, loaded.etag, new AbortController().signal)).resolves.toMatchObject({etag: '"18"', lifecycle: 'SAVED'});
    expect(fetch.mock.calls[1][1]).toMatchObject({method: 'PUT', headers: {'If-Match': '"17"'}, body: JSON.stringify(payload)});
  });
  it.each([null, 'W/"1"', '1', '"0"'])('rejects missing/malformed strong ETag %s', async etag => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify(recipeFixture), {headers: etag ? {ETag: etag} : {}})));
    await expect(getRecipe('dev-user-a', 'recipe-1', new AbortController().signal)).rejects.toMatchObject({kind: 'response'});
  });
  it('confirms with the full corrected form in one POST and never retries a conflict', async () => {
    const {confirmRecipe} = await import('./recipes');
    const fetch = vi.fn().mockResolvedValue(new Response(JSON.stringify({code: 'VERSION_CONFLICT'}), {status: 409}));
    vi.stubGlobal('fetch', fetch);
    const payload = {title: 'Sopa', ingredients: [{rawText: 'Agua'}], steps: [{order: 1, instruction: 'Cocer'}], provenance: {type: 'ORIGINAL' as const}};
    await expect(confirmRecipe('dev-user-a', 'id/1', payload, '"4"', new AbortController().signal)).rejects.toMatchObject({problem: {code: 'VERSION_CONFLICT'}});
    expect(fetch).toHaveBeenCalledOnce();
    expect(fetch.mock.calls[0]).toEqual(['/api/v1/me/recipes/id%2F1/confirm', expect.objectContaining({method: 'POST', headers: expect.objectContaining({'If-Match': '"4"'}), body: JSON.stringify(payload)})]);
  });
  it('binds saved list responses to the requested view', async () => {
    const saved = {recipeId: 'one', title: 'Sopa', lifecycle: 'SAVED', visibility: 'PRIVATE', sourceType: 'ORIGINAL', createdAt: recipeFixture.createdAt, updatedAt: recipeFixture.updatedAt};
    const fetch = vi.fn().mockResolvedValueOnce(new Response(JSON.stringify({items: [saved], nextCursor: null})))
      .mockResolvedValueOnce(new Response(JSON.stringify({items: [saved], nextCursor: null})));
    vi.stubGlobal('fetch', fetch);
    await expect(listRecipes('dev-user-a', null, new AbortController().signal, 'PRIVATE')).resolves.toMatchObject({items: [saved]});
    expect(fetch.mock.calls[0][0]).toContain('view=PRIVATE');
    await expect(listRecipes('dev-user-a', null, new AbortController().signal)).rejects.toMatchObject({kind: 'response'});
  });
});
