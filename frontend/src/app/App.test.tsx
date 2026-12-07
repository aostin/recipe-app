import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider, useNavigate } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';
import { createRecipe, getRecipe, RecipeApiError, type RecipeDetail } from '../shared/api/recipes';
import { deferred, recipeFixture } from '../test/recipeFixture';

vi.mock('../shared/api/recipes', async importOriginal => ({
  ...await importOriginal<typeof import('../shared/api/recipes')>(), createRecipe: vi.fn(), getRecipe: vi.fn(),
}));
const create = vi.mocked(createRecipe);
const get = vi.mocked(getRecipe);
beforeEach(() => { create.mockReset(); get.mockReset(); get.mockResolvedValue(recipeFixture); create.mockResolvedValue(recipeFixture); });
afterEach(() => vi.unstubAllEnvs());
function renderApp(path = '/recipes/new', withNavigation = false) {
  const user = userEvent.setup();
  function Navigation() {
    const navigate = useNavigate();
    return <button onClick={() => navigate('/recipes/second')}>Test second route</button>;
  }
  const router = createMemoryRouter([{ path: '*', element: <><App />{withNavigation && <Navigation />}</> }], { initialEntries: [path] });
  const view = render(<RouterProvider router={router} />);
  return { user, ...view };
}
const chooseActor = async (user: ReturnType<typeof userEvent.setup>, actor = 'dev-user-a') => user.selectOptions(screen.getByLabelText('Usuario de prueba'), actor);
const recipeText = () => screen.getByRole('textbox', { name: /Texto de la receta/ });

describe('private draft screens', () => {
  it('starts without an implicit actor and disables creation', () => {
    renderApp();
    expect(screen.getByLabelText('Usuario de prueba')).toHaveValue('');
    expect(recipeText()).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Crear borrador' })).toBeDisabled();
    expect(get).not.toHaveBeenCalled();
  });
  it('creates a draft and opens its editor for review', async () => {
    const { user } = renderApp();
    await chooseActor(user);
    await user.type(recipeText(), 'Lentejas de casa\n300 g de lentejas');
    await user.click(screen.getByRole('button', { name: 'Crear borrador' }));
    expect(await screen.findByRole('heading', { name: 'Editar receta', level: 1 })).toBeVisible();
    expect(await screen.findByLabelText('Título de la receta')).toHaveValue('Lentejas de casa');
    expect(create).toHaveBeenCalledWith('dev-user-a', { text: 'Lentejas de casa\n300 g de lentejas', source: { type: 'ORIGINAL' } }, expect.any(AbortSignal));
    expect(get).toHaveBeenCalledWith('dev-user-a', 'recipe-1', expect.any(AbortSignal));
    expect(screen.getByText('Privada')).toBeVisible();
    expect(screen.getByRole('button', {name: 'Añadir ingrediente'})).toBeVisible();
  });
  it('supports direct detail navigation after selecting an actor', async () => {
    const { user } = renderApp('/recipes/recipe-1');
    expect(get).not.toHaveBeenCalled();
    await chooseActor(user);
    expect(await screen.findByRole('heading', { name: 'Lentejas de casa', level: 1 })).toBeVisible();
  });
  it('sends external provenance and omits the blank optional URL', async () => {
    const { user } = renderApp();
    await chooseActor(user);
    await user.type(recipeText(), 'Sopa');
    await user.selectOptions(screen.getByLabelText('¿De dónde viene esta receta?'), 'EXTERNAL');
    await user.type(screen.getByLabelText('Nombre de la fuente'), ' Mi libro ');
    await user.type(screen.getByLabelText('Autor o autora'), 'Ana');
    await user.click(screen.getByRole('button', { name: 'Crear borrador' }));
    await waitFor(() => expect(create).toHaveBeenCalledWith('dev-user-a', { text: 'Sopa', source: { type: 'EXTERNAL', sourceName: 'Mi libro', sourceAuthor: 'Ana' } }, expect.any(AbortSignal)));
  });
  it('shows field validation without sending an empty recipe', async () => {
    const { user } = renderApp();
    await chooseActor(user);
    await user.click(screen.getByRole('button', { name: 'Crear borrador' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Revisa los campos indicados');
    expect(recipeText()).toHaveAttribute('aria-invalid', 'true');
    expect(recipeText()).toHaveAccessibleDescription(/Pega el texto/);
    expect(create).not.toHaveBeenCalled();
  });
  it('prevents concurrent creation and aborts when leaving the form', async () => {
    const pending = deferred<RecipeDetail>();
    create.mockReturnValue(pending.promise);
    const { user, unmount } = renderApp();
    await chooseActor(user);
    await user.type(recipeText(), 'Sopa');
    const form = screen.getByRole('button', { name: 'Crear borrador' }).closest('form')!;
    fireEvent.submit(form);
    fireEvent.submit(form);
    expect(create).toHaveBeenCalledTimes(1);
    expect(screen.getByRole('button', { name: 'Creando…' })).toBeDisabled();
    const signal = create.mock.calls[0][2];
    unmount();
    expect(signal.aborted).toBe(true);
    await act(async () => pending.resolve(recipeFixture));
  });
  it.each(['transport', 'response'] as const)('preserves input and explains uncertain %s creation without automatic retry', async kind => {
    create.mockRejectedValue(new RecipeApiError(kind));
    const { user } = renderApp();
    await chooseActor(user);
    await user.type(recipeText(), 'Sopa');
    await user.click(screen.getByRole('button', { name: 'Crear borrador' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Resultado sin confirmar');
    expect(recipeText()).toHaveValue('Sopa');
    expect(create).toHaveBeenCalledTimes(1);
  });
  it.each(['NOT_FOUND', 'UNAUTHENTICATED', 'STORAGE_UNAVAILABLE', 'PROFILE_REQUIRED', 'ACCOUNT_DELETING', 'ACCOUNT_INACTIVE', 'INTERNAL_ERROR', '__proto__'])('presents the %s API problem safely', async code => {
    get.mockRejectedValue(new RecipeApiError('problem', { code, traceId: 'trace-test' }));
    const { user } = renderApp('/recipes/recipe-1');
    await chooseActor(user);
    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo abrir la receta');
    expect(screen.queryByRole('heading', { name: 'Lentejas de casa' })).not.toBeInTheDocument();
    await user.click(screen.getByText('Referencia para diagnóstico'));
    expect(screen.getByText('trace-test')).toBeVisible();
  });
  it('clears private form and errors when switching actor', async () => {
    create.mockRejectedValue(new RecipeApiError('transport'));
    const { user } = renderApp();
    await chooseActor(user);
    await user.type(recipeText(), 'Private text A');
    await user.click(screen.getByRole('button', { name: 'Crear borrador' }));
    await screen.findByRole('alert');
    await chooseActor(user, 'dev-user-b');
    expect(recipeText()).toHaveValue('');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
  it('ignores a creation response from the previous actor even if the mock ignores abort', async () => {
    const pending = deferred<RecipeDetail>();
    create.mockReturnValue(pending.promise);
    const { user } = renderApp();
    await chooseActor(user);
    await user.type(recipeText(), 'Private text A');
    await user.click(screen.getByRole('button', { name: 'Crear borrador' }));
    await chooseActor(user, 'dev-user-b');
    await act(async () => pending.resolve(recipeFixture));
    expect(recipeText()).toHaveValue('');
    expect(get).not.toHaveBeenCalled();
  });
  it('clears private detail immediately and rejects a late previous-actor response', async () => {
    const pending = deferred<RecipeDetail>();
    get.mockReturnValueOnce(pending.promise).mockRejectedValueOnce(new RecipeApiError('problem', { code: 'NOT_FOUND' }));
    const { user } = renderApp('/recipes/recipe-1');
    await chooseActor(user);
    await chooseActor(user, 'dev-user-b');
    await screen.findByRole('alert');
    await act(async () => pending.resolve(recipeFixture));
    expect(screen.queryByRole('heading', { name: 'Lentejas de casa' })).not.toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('No se pudo abrir');
  });
  it('does not display stale content across recipe routes, including late resolutions', async () => {
    const pending = deferred<RecipeDetail>();
    get.mockReturnValueOnce(pending.promise).mockResolvedValueOnce({ ...recipeFixture, recipeId: 'second', title: 'Segunda receta' });
    const { user } = renderApp('/recipes/first', true);
    await chooseActor(user);
    await user.click(screen.getByRole('button', { name: 'Test second route' }));
    await screen.findByRole('heading', { name: 'Segunda receta' });
    await act(async () => pending.resolve(recipeFixture));
    expect(screen.queryByRole('heading', { name: 'Lentejas de casa' })).not.toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Segunda receta' })).toBeVisible();
  });
  it('shows structured quantities and units with a free-text fallback when ingredient name is absent', async () => {
    get.mockResolvedValue({...recipeFixture, ingredients: [
      {rawText: 'Agua', quantity: 500, unit: 'ml'},
      {rawText: '300 g de lentejas', name: 'Lentejas', quantity: 300, unit: 'g'},
      {rawText: '1 kg harina', quantity: 1, unit: 'kg'},
    ]});
    const {user} = renderApp('/recipes/recipe-1');
    await chooseActor(user);
    expect(await screen.findByText('500 ml Agua', {exact: true})).toBeVisible();
    expect(screen.getByText('300 g Lentejas', {exact: true})).toBeVisible();
    expect(screen.getByText('1 kg harina', {exact: true})).toBeVisible();
    expect(screen.queryByText('1 kg 1 kg harina')).not.toBeInTheDocument();
  });
  it('renders empty titles and untrusted provenance as inert text', async () => {
    get.mockResolvedValue({ ...recipeFixture, title: '', provenance: { type: 'EXTERNAL', sourceName: '<img src=x onerror=alert(1)>', sourceUrl: 'https://example.com/' } });
    const { user } = renderApp('/recipes/recipe-1');
    await chooseActor(user);
    expect(await screen.findByRole('heading', { name: 'Borrador sin título' })).toBeVisible();
    expect(screen.getByText('<img src=x onerror=alert(1)>')).toBeVisible();
    expect(document.querySelector('img')).toBeNull();
    expect(screen.queryByRole('link', { name: 'https://example.com/' })).not.toBeInTheDocument();
  });
  it('offers no private operations in a production build', () => {
    vi.stubEnv('DEV', false);
    renderApp();
    expect(screen.queryByLabelText('Usuario de prueba')).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Crear borrador' })).not.toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Esta entrega funciona en desarrollo local');
    expect(get).not.toHaveBeenCalled();
  });
});
