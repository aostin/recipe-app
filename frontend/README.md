# Local private-draft UI

React, TypeScript and Vite with React Router and native fetch. Three responsive
screens list private drafts, create a draft and retrieve its read-only detail.
Identity and parsing remain explicit local simulations.

## Run locally

Use the WSL terminal. Node/npm are installed through nvm; if they are missing from
PATH, run `source ~/.nvm/nvm.sh`. This delivery was checked with Node 24 and npm 11.

From the repository root, prepare DynamoDB and start the API as described in the
[root README](../README.md). Then, in another terminal:

```bash
cd frontend
npm ci
npm run dev
```

Open http://127.0.0.1:5173. Select a development user before creating or reading a
recipe. There is no default user and the selection is not persisted across reloads.
The Vite server binds to loopback and proxies `/api` to `http://127.0.0.1:8080`.
Ports are fixed; an existing listener causes startup to fail rather than silently
changing the URL.

- `/recipes/new`: paste text and choose original/external provenance.
- `/recipes/{recipeId}`: private detail, including direct navigation and reload.
- `/recipes` (also the default landing route): own drafts, 20 candidates per page,
  `Cargar más`, explicit refresh and links to detail. The count is loaded cards,
  not a total. A short/empty page can still offer continuation. The index is
  eventually consistent; refresh if a new draft has not appeared yet.
- The creation screen retains the lookup form for a known opaque identifier.

Run the updated `python3 scripts/local-setup.py` before the API to add the catalog
index to existing local data. It preserves profiles/recipes and their revisions.

The backend parser only derives a title from the first line. Ingredients and steps
remain empty. This UI cannot edit, confirm, publish or delete a recipe. The static
production build disables private operations until real authentication is added;
`npm run preview` is a build inspection tool, not a fully functional product runtime.

## Checks

```bash
npm run typecheck
npm test
npm run build
npx playwright install chromium --only-shell
```

Browser tests start and stop their own Vite server. Run them with the temporary
wrapper from the repository root, so failure traces/results are removed afterwards:

```bash
./scripts/with-temp.sh bash -c 'cd frontend && npm run test:e2e'
```

That command runs form/layout checks and explicitly skips the real API cases.
For all cases, first start Quarkus dev and prepare `recipe-app-local` with active
`dev-user-a` / `dev-user-b` profiles and GSI1 at the default local endpoint, then run:

```bash
RECIPE_E2E_REAL_API=true ./scripts/with-temp.sh bash -c 'cd frontend && npm run test:e2e'
```

Real API cases create unique synthetic recipes and remove only their exact recipe
and ownership-marker rows in a `finally` block using the local AWS CLI. They never
scan or delete tables and always use a fixed loopback endpoint and fake credentials.
`RECIPE_E2E_TABLE` may name the same alternative local table used by the API; it
affects cleanup only and must match the running API. The list case creates 21
synthetic recipes per viewport, checks pagination/refresh/detail/actor isolation
and removes only those known IDs. Do not run these cases concurrently with manual
editing or against any remote endpoint.
Chromium lives in Playwright's reusable user cache. `node_modules`, the lockfile
and build artifacts are retained; they are not scratch files.

## Structure and limitations

`src/shared/components` contains accessible field, button, panel, badge and feedback
primitives. `src/features/recipes` owns the three screens and reusable recipe card, form transport validation
and recipe-specific messaging. `src/shared/api/recipes.ts` owns DTOs, fetch and
Problem decoding. `src/app` owns navigation, development-session lifetime and styles.

Layouts use flexible grids and mobile breakpoints rather than fixed page widths.
Private responses use `cache: no-store`; no private content or actor selection is
written to localStorage, sessionStorage or a service worker. Changing actors clears
the workspace and invalidates outstanding responses. Aborting a creation request
does not undo a server write; creation is never retried automatically.

See the [listing record](../docs/features/private-recipe-list.md) and
[original UI record](../docs/features/private-recipe-ui.md) for precise evidence,
review scope and remaining limitations. PWA, real identity/AI and hosting are later work.
