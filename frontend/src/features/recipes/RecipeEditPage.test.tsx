import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from '../../app/App';
import { confirmRecipe, getRecipe, listRecipes, RecipeApiError, updateRecipe, type RecipeDetail } from '../../shared/api/recipes';
import { deferred, recipeFixture } from '../../test/recipeFixture';

vi.mock('../../shared/api/recipes', async original => ({...await original<typeof import('../../shared/api/recipes')>(), getRecipe: vi.fn(), updateRecipe: vi.fn(), confirmRecipe: vi.fn(), listRecipes: vi.fn()}));
const get = vi.mocked(getRecipe);
const update = vi.mocked(updateRecipe);
const confirm = vi.mocked(confirmRecipe);
const list = vi.mocked(listRecipes);
function renderEditor(initialEntries = ['/recipes/recipe-1/edit']) {
  const router = createMemoryRouter([{path: '*', element: <App />}], {initialEntries});
  const view = render(<RouterProvider router={router} />);
  return {...view, router, user: userEvent.setup()};
}
async function open(user: ReturnType<typeof userEvent.setup>) {
  await user.selectOptions(screen.getByLabelText('Usuario de prueba'), 'dev-user-a');
  await screen.findByLabelText('Título de la receta');
}
beforeEach(() => {
  vi.restoreAllMocks(); get.mockReset(); update.mockReset(); confirm.mockReset(); list.mockReset();
  get.mockResolvedValue(recipeFixture);
  update.mockResolvedValue({...recipeFixture, version: 2, etag: '"2"'});
  confirm.mockResolvedValue({...recipeFixture, lifecycle: 'SAVED', version: 2, etag: '"2"'});
  list.mockResolvedValue({items: [], nextCursor: null});
});
describe('recipe editing lifecycle', () => {
  it('saves incomplete drafts with the actual ETag and only editable roots', async () => {
    const {user, router} = renderEditor(); await open(user);
    await user.clear(screen.getByLabelText('Título de la receta'));
    await user.click(screen.getByRole('button', {name: 'Añadir ingrediente'}));
    await user.click(screen.getByRole('button', {name: 'Guardar borrador'}));
    await waitFor(() => expect(router.state.location.pathname).toBe('/recipes/recipe-1'));
    expect(update).toHaveBeenCalledExactlyOnceWith('dev-user-a', 'recipe-1', {title: '', ingredients: [{rawText: ''}], steps: [], provenance: {type: 'ORIGINAL'}}, '"1"', expect.any(AbortSignal));
    expect(confirm).not.toHaveBeenCalled();
  });
  it.each([false, true])('keeps ORIGINAL provenance visible and preserves it when title-only changed=%s', async changeTitle => {
    const provenance = {type: 'ORIGINAL' as const, sourceUrl: 'https://example.com/my-notes', sourceName: 'Family notes', sourceAuthor: 'Ana'};
    get.mockResolvedValue({...recipeFixture, provenance});
    const {user} = renderEditor(); await open(user);
    expect(screen.getByLabelText('Enlace de la fuente')).toHaveValue(provenance.sourceUrl);
    expect(screen.getByLabelText('Nombre de la fuente')).toHaveValue(provenance.sourceName);
    expect(screen.getByLabelText('Autor o autora')).toHaveValue('Ana');
    if (changeTitle) await user.type(screen.getByLabelText('Título de la receta'), ' editada');
    await user.click(screen.getByRole('button', {name: 'Guardar borrador'}));
    await waitFor(() => expect(update).toHaveBeenCalledOnce());
    expect(update.mock.calls[0][2]).toMatchObject({title: changeTitle ? 'Lentejas de casa editada' : 'Lentejas de casa', provenance});
  });
  it('requires complete confirmation, then submits the corrected form atomically', async () => {
    const {user} = renderEditor(); await open(user);
    await user.click(screen.getByRole('button', {name: 'Confirmar receta'}));
    expect(confirm).not.toHaveBeenCalled();
    expect(screen.getByText('Añade al menos un ingrediente.')).toBeVisible();
    await user.click(screen.getByRole('button', {name: 'Añadir ingrediente'}));
    await user.type(screen.getByLabelText('Ingrediente 1', {exact: true}), '300 g de lentejas');
    await user.type(screen.getByLabelText('Cantidad · ingrediente 1'), '300');
    await user.click(screen.getByRole('button', {name: 'Añadir paso'}));
    await user.type(screen.getByLabelText('Preparación · paso 1'), 'Cocer con verduras.');
    await user.click(screen.getByRole('button', {name: 'Confirmar receta'}));
    await waitFor(() => expect(confirm).toHaveBeenCalledOnce());
    expect(confirm.mock.calls[0][2]).toMatchObject({ingredients: [{rawText: '300 g de lentejas', quantity: 300}], steps: [{order: 1, instruction: 'Cocer con verduras.'}]});
    expect(update).not.toHaveBeenCalled();
  });
  it('edits saved recipes without offering a second confirmation or accepting incomplete content', async () => {
    get.mockResolvedValue({...recipeFixture, lifecycle: 'SAVED', ingredients: [{rawText: 'Agua'}], steps: [{order: 1, instruction: 'Cocer'}]});
    const {user} = renderEditor(); await open(user);
    expect(screen.queryByRole('button', {name: 'Confirmar receta'})).not.toBeInTheDocument();
    await user.clear(screen.getByLabelText('Título de la receta'));
    await user.click(screen.getByRole('button', {name: 'Guardar cambios'}));
    expect(screen.getByLabelText('Título de la receta')).toHaveAttribute('aria-invalid', 'true');
    expect(update).not.toHaveBeenCalled();
  });
  it('does not send invalid quantity text or convert blanks to zero', async () => {
    const {user} = renderEditor(); await open(user);
    await user.click(screen.getByRole('button', {name: 'Añadir ingrediente'}));
    await user.type(screen.getByLabelText('Cantidad · ingrediente 1'), '1.0001');
    await user.click(screen.getByRole('button', {name: 'Guardar borrador'}));
    expect(screen.getByLabelText('Cantidad · ingrediente 1')).toHaveAttribute('aria-invalid', 'true');
    expect(update).not.toHaveBeenCalled();
  });
  it('reorders and removes rows and renumbers submitted steps', async () => {
    get.mockResolvedValue({...recipeFixture, ingredients: [{rawText: 'A'}, {rawText: 'B'}], steps: [{order: 1, instruction: 'Primero'}, {order: 2, instruction: 'Segundo'}]});
    const {user} = renderEditor(); await open(user);
    await user.click(screen.getByRole('button', {name: 'Subir ingrediente 2'}));
    expect(screen.getByLabelText('Ingrediente 1', {exact: true})).toHaveValue('B');
    await user.click(screen.getByRole('button', {name: 'Eliminar ingrediente 2'}));
    await user.click(screen.getByRole('button', {name: 'Subir paso 2'}));
    await user.click(screen.getByRole('button', {name: 'Guardar borrador'}));
    await waitFor(() => expect(update).toHaveBeenCalledOnce());
    expect(update.mock.calls[0][2]).toMatchObject({ingredients: [{rawText: 'B'}], steps: [{order: 1, instruction: 'Segundo'}, {order: 2, instruction: 'Primero'}]});
  });
  it('locks fields and duplicate submissions during a conditional write', async () => {
    const pending = deferred<RecipeDetail>(); update.mockReturnValue(pending.promise);
    const {user, unmount} = renderEditor(); await open(user);
    await user.type(screen.getByLabelText('Título de la receta'), ' editada');
    const form = screen.getByRole('button', {name: 'Guardar borrador'}).closest('form')!;
    fireEvent.submit(form); fireEvent.submit(form);
    expect(update).toHaveBeenCalledOnce();
    expect(screen.getByLabelText('Título de la receta')).toBeDisabled();
    expect(screen.getByRole('button', {name: 'Confirmar receta'})).toBeDisabled();
    unmount(); expect(update.mock.calls[0][4].aborted).toBe(true);
    await act(async () => pending.resolve(recipeFixture));
  });
  it.each(['VERSION_CONFLICT', 'STORAGE_UNAVAILABLE', 'INTERNAL_ERROR'])('retains the form and requires explicit reload after %s', async code => {
    update.mockRejectedValue(new RecipeApiError('problem', {code}));
    const {user} = renderEditor(); await open(user);
    await user.type(screen.getByLabelText('Título de la receta'), ' local');
    await user.click(screen.getByRole('button', {name: 'Guardar borrador'}));
    expect(await screen.findByRole('alert')).toHaveTextContent(code === 'VERSION_CONFLICT' ? 'otra sesión' : 'Resultado sin confirmar');
    expect(screen.getByLabelText('Título de la receta')).toHaveValue('Lentejas de casa local');
    expect(screen.getByRole('button', {name: 'Guardar borrador'})).toBeDisabled();
    expect(update).toHaveBeenCalledOnce();
    const consent = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true);
    await user.click(screen.getByRole('button', {name: 'Recargar receta'}));
    expect(get).toHaveBeenCalledOnce();
    await user.click(screen.getByRole('button', {name: 'Recargar receta'}));
    await waitFor(() => expect(get).toHaveBeenCalledTimes(2));
    expect(await screen.findByLabelText('Título de la receta')).toHaveValue('Lentejas de casa');
    expect(consent).toHaveBeenCalledTimes(2);
  });
  it('guards SPA navigation, actor selection and beforeunload without losing cancelled edits', async () => {
    const {user, router} = renderEditor(); await open(user);
    await user.type(screen.getByLabelText('Título de la receta'), ' local');
    const consent = vi.spyOn(window, 'confirm').mockReturnValue(false);
    await user.click(screen.getByRole('link', {name: 'Mis recetas'}));
    expect(router.state.location.pathname).toBe('/recipes/recipe-1/edit');
    await user.selectOptions(screen.getByLabelText('Usuario de prueba'), 'dev-user-b');
    expect(screen.getByLabelText('Usuario de prueba')).toHaveValue('dev-user-a');
    expect(screen.getByLabelText('Título de la receta')).toHaveValue('Lentejas de casa local');
    const event = new Event('beforeunload', {cancelable: true});
    window.dispatchEvent(event); expect(event.defaultPrevented).toBe(true);
    consent.mockReturnValue(true);
    await user.selectOptions(screen.getByLabelText('Usuario de prueba'), 'dev-user-b');
    await waitFor(() => expect(get).toHaveBeenLastCalledWith('dev-user-b', 'recipe-1', expect.any(AbortSignal)));
    expect(screen.getByLabelText('Título de la receta')).toHaveValue('Lentejas de casa');
  });
  it('rejects a late write response from the previous actor', async () => {
    const pending = deferred<RecipeDetail>(); update.mockReturnValue(pending.promise);
    const {user, router} = renderEditor(); await open(user);
    await user.type(screen.getByLabelText('Título de la receta'), ' A');
    await user.click(screen.getByRole('button', {name: 'Guardar borrador'}));
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    await user.selectOptions(screen.getByLabelText('Usuario de prueba'), 'dev-user-b');
    await screen.findByLabelText('Título de la receta');
    await act(async () => pending.resolve({...recipeFixture, title: 'Late private A'}));
    expect(router.state.location.pathname).toBe('/recipes/recipe-1/edit');
    expect(screen.getByLabelText('Título de la receta')).not.toHaveValue('Late private A');
  });
  it('cancels or accepts actual history back navigation with unsaved edits', async () => {
    const {user, router} = renderEditor(['/recipes', '/recipes/recipe-1/edit']); await open(user);
    await user.type(screen.getByLabelText('Título de la receta'), ' local');
    const consent = vi.spyOn(window, 'confirm').mockReturnValue(false);
    await act(async () => { await router.navigate(-1); });
    await waitFor(() => expect(consent).toHaveBeenCalledOnce());
    expect(router.state.location.pathname).toBe('/recipes/recipe-1/edit');
    expect(screen.getByLabelText('Título de la receta')).toHaveValue('Lentejas de casa local');
    consent.mockReturnValue(true);
    await act(async () => { await router.navigate(-1); });
    await waitFor(() => expect(router.state.location.pathname).toBe('/recipes'));
    expect(screen.queryByLabelText('Título de la receta')).not.toBeInTheDocument();
  });
  it('switches list views without reusing draft cursors or accepting late draft responses', async () => {
    const pending = deferred<Awaited<ReturnType<typeof listRecipes>>>();
    list.mockReturnValueOnce(pending.promise).mockResolvedValueOnce({items: [], nextCursor: null});
    const {user, router} = renderEditor(); await open(user);
    await act(async () => { await router.navigate('/recipes'); });
    await user.click(screen.getByRole('link', {name: /^Guardadas$/}));
    expect(list).toHaveBeenLastCalledWith('dev-user-a', null, expect.any(AbortSignal), 'PRIVATE');
    expect(router.state.location.search).toBe('?view=PRIVATE');
    await act(async () => pending.resolve({items: [], nextCursor: 'draftcursor'}));
    expect(screen.queryByRole('button', {name: 'Cargar más'})).not.toBeInTheDocument();
    expect(screen.getByText('Todavía no tienes recetas guardadas')).toBeVisible();
  });
});
