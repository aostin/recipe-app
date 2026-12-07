import type { RecipeDetail } from '../shared/api/recipes';

export const recipeFixture: RecipeDetail = {
  etag: '"1"', recipeId: 'recipe-1', ownerId: 'dev-user-a', title: 'Lentejas de casa', lifecycle: 'DRAFT', visibility: 'PRIVATE',
  ingredients: [], steps: [], provenance: { type: 'ORIGINAL' },
  createdAt: '2026-12-06T12:00:00Z', updatedAt: '2026-12-06T12:00:00Z', version: 1, contentRevision: 1,
};
export function deferred<T>() {
  let resolve!: (value: T) => void;
  let reject!: (reason: unknown) => void;
  const promise = new Promise<T>((res, rej) => { resolve = res; reject = rej; });
  return { promise, resolve, reject };
}
