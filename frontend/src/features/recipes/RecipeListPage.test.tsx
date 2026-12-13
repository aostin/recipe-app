import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import { DevelopmentSession, useDevelopmentSession } from '../../app/DevelopmentSession';
import { listRecipes, type RecipeCardData, type RecipeListPageData } from '../../shared/api/recipes';
import { deferred } from '../../test/recipeFixture';
import { RecipeListPage } from './RecipeListPage';

vi.mock('../../shared/api/recipes', async importOriginal => ({
  ...await importOriginal<typeof import('../../shared/api/recipes')>(), listRecipes: vi.fn(),
}));
const list = vi.mocked(listRecipes);
const recipe = (id: string, title = `Receta ${id}`): RecipeCardData => ({
  recipeId: id, title, lifecycle: 'DRAFT', visibility: 'PRIVATE', sourceType: 'ORIGINAL',
  createdAt: '2026-12-01T10:00:00Z', updatedAt: '2026-12-01T10:00:00Z',
});
function renderPage() {
  function SessionControls() {
    const { selectActor } = useDevelopmentSession();
    return <><button onClick={() => selectActor('dev-user-a')}>Usar A</button><button onClick={() => selectActor('dev-user-b')}>Usar B</button></>;
  }
  return { user: userEvent.setup(), ...render(<DevelopmentSession><MemoryRouter><SessionControls /><RecipeListPage /></MemoryRouter></DevelopmentSession>) };
}
beforeEach(() => list.mockReset());

describe('owned draft list', () => {
  it('does not request private data without an explicitly selected actor', () => {
    renderPage();
    expect(screen.getByText('Elige un usuario de prueba')).toBeVisible();
    expect(list).not.toHaveBeenCalled();
  });
  it('loads the selected actor and links reusable cards to canonical details', async () => {
    const pending = deferred<RecipeListPageData>();
    list.mockReturnValue(pending.promise);
    const { user } = renderPage();
    await user.click(screen.getByRole('button', { name: 'Usar A' }));
    expect(screen.getByRole('status')).toHaveTextContent('Cargando tus borradores');
    await act(async () => pending.resolve({ items: [recipe('one', 'Lentejas de casa')], nextCursor: null }));
    expect(await screen.findByRole('link', { name: /Lentejas de casa/ })).toHaveAttribute('href', '/recipes/one');
    expect(list).toHaveBeenCalledWith('dev-user-a', null, expect.any(AbortSignal), 'DRAFT');
    expect(screen.getByText('1 borrador cargado')).toBeVisible();
  });
  it('retries an initial failure explicitly', async () => {
    list.mockRejectedValueOnce(new Error()).mockResolvedValueOnce({ items: [recipe('one')], nextCursor: null });
    const { user } = renderPage();
    await user.click(screen.getByRole('button', { name: 'Usar A' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudieron cargar tus recetas');
    await user.click(screen.getByRole('button', { name: 'Reintentar' }));
    await screen.findByRole('link', { name: /Receta one/ });
    expect(list.mock.calls[1][1]).toBeNull();
  });
  it('shows an empty collection only after the cursor ends', async () => {
    list.mockResolvedValue({ items: [], nextCursor: null });
    const { user } = renderPage();
    await user.click(screen.getByRole('button', { name: 'Usar A' }));
    expect(await screen.findByText('Todavía no tienes borradores')).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Cargar más' })).not.toBeInTheDocument();
  });
  it('keeps continuation available after an empty filtered page', async () => {
    list.mockResolvedValueOnce({ items: [], nextCursor: 'later' }).mockResolvedValueOnce({ items: [recipe('one')], nextCursor: null });
    const { user } = renderPage();
    await user.click(screen.getByRole('button', { name: 'Usar A' }));
    await screen.findByText('Todavía no hay resultados en este tramo');
    expect(screen.queryByText('Todavía no tienes borradores')).not.toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Cargar más' }));
    await screen.findByRole('link', { name: /Receta one/ });
    expect(list.mock.calls[1][1]).toBe('later');
  });
  it('appends pages without duplicate cards', async () => {
    list.mockResolvedValueOnce({ items: [recipe('one')], nextCursor: 'page2' })
      .mockResolvedValueOnce({ items: [recipe('one'), recipe('two')], nextCursor: null });
    const { user } = renderPage();
    await user.click(screen.getByRole('button', { name: 'Usar A' }));
    await screen.findByRole('link', { name: /Receta one/ });
    await user.click(screen.getByRole('button', { name: 'Cargar más' }));
    await screen.findByRole('link', { name: /Receta two/ });
    expect(screen.getAllByRole('listitem')).toHaveLength(2);
    expect(screen.getByText('2 borradores cargados')).toBeVisible();
  });
  it('preserves cards and the cursor after next-page failure', async () => {
    list.mockResolvedValueOnce({ items: [recipe('one')], nextCursor: 'samecursor' })
      .mockRejectedValueOnce(new Error()).mockResolvedValueOnce({ items: [recipe('two')], nextCursor: null });
    const { user } = renderPage();
    await user.click(screen.getByRole('button', { name: 'Usar A' }));
    await screen.findByRole('link', { name: /Receta one/ });
    await user.click(screen.getByRole('button', { name: 'Cargar más' }));
    await screen.findByRole('alert');
    expect(screen.getByRole('link', { name: /Receta one/ })).toBeVisible();
    await user.click(screen.getByRole('button', { name: 'Reintentar carga' }));
    await screen.findByRole('link', { name: /Receta two/ });
    expect(list.mock.calls[1][1]).toBe('samecursor');
    expect(list.mock.calls[2][1]).toBe('samecursor');
  });
  it('refresh supersedes pagination even if the old promise ignores abort', async () => {
    const pending = deferred<RecipeListPageData>();
    list.mockResolvedValueOnce({ items: [recipe('old')], nextCursor: 'oldpage' }).mockReturnValueOnce(pending.promise)
      .mockResolvedValueOnce({ items: [recipe('fresh')], nextCursor: null });
    const { user } = renderPage();
    await user.click(screen.getByRole('button', { name: 'Usar A' }));
    await screen.findByRole('link', { name: /Receta old/ });
    await user.click(screen.getByRole('button', { name: 'Cargar más' }));
    const signal = list.mock.calls[1][2];
    await user.click(screen.getByRole('button', { name: 'Actualizar' }));
    expect(signal.aborted).toBe(true);
    await screen.findByRole('link', { name: /Receta fresh/ });
    await act(async () => pending.resolve({ items: [recipe('stale')], nextCursor: 'stale' }));
    expect(screen.queryByRole('link', { name: /Receta stale/ })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Receta old/ })).not.toBeInTheDocument();
  });
  it('clears private results and ignores the previous actor response', async () => {
    const pending = deferred<RecipeListPageData>();
    list.mockResolvedValueOnce({ items: [recipe('a', 'Privada A')], nextCursor: 'pageA' }).mockReturnValueOnce(pending.promise)
      .mockResolvedValueOnce({ items: [recipe('b', 'Privada B')], nextCursor: null });
    const { user } = renderPage();
    await user.click(screen.getByRole('button', { name: 'Usar A' }));
    await screen.findByRole('link', { name: /Privada A/ });
    await user.click(screen.getByRole('button', { name: 'Cargar más' }));
    await user.click(screen.getByRole('button', { name: 'Usar B' }));
    await screen.findByRole('link', { name: /Privada B/ });
    await act(async () => pending.resolve({ items: [recipe('late', 'Secreto de A')], nextCursor: null }));
    expect(screen.queryByRole('link', { name: /Privada A|Secreto de A/ })).not.toBeInTheDocument();
    expect(list.mock.calls[1][2].aborted).toBe(true);
  });
  it('aborts on unmount and tolerates a late result', async () => {
    const pending = deferred<RecipeListPageData>();
    list.mockReturnValue(pending.promise);
    const { user, unmount } = renderPage();
    await user.click(screen.getByRole('button', { name: 'Usar A' }));
    const signal = list.mock.calls[0][2];
    unmount();
    expect(signal.aborted).toBe(true);
    await act(async () => pending.resolve({ items: [recipe('late')], nextCursor: null }));
  });
});
