# Recipe editing and confirmation / frontend

## Goal, scope and ownership

- Status: completed; final unit/build, integrated browser and independent reviews
  passed. Coordinator integrates final checkpoint closure after specialist handoff.
- Authorization: user approved feature 1 and autonomous continuation on
  2026-12-07; coordinator assigned `frontend/**` and this note only.
- Owner: frontend specialist. Backend/OpenAPI and shared documentation belong to
  other agents; their changes were preserved.
- Scope: reusable responsive editor for DRAFT/SAVED, atomic confirmation, actual
  response ETags, saved catalog view and navigation/session guards. No dependency,
  cloud, real identity/AI, publication/deletion or private persistence changes.

## Checkout and freshness

- Checkout: `/home/agustin/projects/recipe-app`, `codex/recipe-edit-confirm`.
- Observed base HEAD: `2bd1d45dfbe6576b7c642695d70eaf8aadf7ba10`.
- Assigned dirty sources: frontend API/session/router/list/detail/create updates;
  new `useUnsavedChanges`, `RecipeEditPage`, `RecipeEditor`, `editorValidation`
  and their behavior/contract tests; browser flow and frontend README.
- Checkpoint: 2026-12-07. Inspect current diff on resume: matching HEAD does not
  imply unchanged sources or current verification.

## Implementation and rationale

- [RecipeEditPage](../../../frontend/src/features/recipes/RecipeEditPage.tsx)
  fetches the canonical detail/ETag, owns the in-memory form and conditional command
  lifetime, and navigates to detail after success. Both draft and saved editing
  use [RecipeEditor](../../../frontend/src/features/recipes/RecipeEditor.tsx),
  reusable ingredient/step rows and shared accessible field/button primitives.
  Confirmation sends corrected content once rather than sequential PUT/POST.
- [Transport](../../../frontend/src/shared/api/recipes.ts) retains the actual ETag
  header, submits only editable fields and does not retry commands. Conflict,
  transport, malformed-response and server/storage failures retain input and
  require explicit reload before further writes. Definite validation/account/auth
  failures allow correction. Fields/actions lock during writes.
- [Editor validation](../../../frontend/src/features/recipes/editorValidation.ts)
  keeps quantities as input strings until validation, then explicitly converts
  accepted values. Unicode and aggregate UTF-8 limits include provenance type;
  Java-compatible blank detection preserves substantive optional strings.
- The existing router dependency now uses its data router for `useBlocker`.
  [Navigation guard](../../../frontend/src/app/useUnsavedChanges.ts) covers links,
  history, actor changes and beforeunload. Actor invalidation remains synchronous
  after consent. Abort plus session/route lifetimes reject stale responses; abort
  cannot undo a server write. No browser storage, automatic retry or merge exists.
- Catalog views use URL query state and remount their request/cursor lifetime when
  changing DRAFT/PRIVATE. Cards and detail badges reflect lifecycle separately
  from private visibility.

## Evidence and review corrections

- Final frontend snapshot, `cd frontend && npm test`: 86 tests passed in 6 files,
  including actual history
  back cancel/accept, actor cancel, stale writes, row reorder/removal, quantities,
  exact ETags, atomic confirm, view/cursor isolation and Unicode byte boundaries.
- `cd frontend && npm run build`: typecheck and Vite production build passed.
  The static production runtime intentionally disables private operations.
- A wrapped `npm run test:e2e` attempt could not start Vite inside the sandbox;
  no browser evidence is claimed from that attempt. Coordinator owns full real
  local API desktop/mobile execution and final focused reruns.
- Early architect/coordinator findings corrected: byte budget includes source
  type; server/storage failures also require reload; Java blank semantics preserve
  NBSP and substantive spaces; saved/generic copy uses recipe terminology; list
  transport always receives view; actual history behavior has a dedicated test.
- Reviewer P2 corrected: detail now combines structured quantity/unit with the
  ingredient name or free-text fallback, avoiding an identical amount prefix
  already present in free text. The focused detail regression covers absent name,
  structured name and prefixed free text. The real browser flow now enters plain
  ingredient text plus separate quantity/unit and asserts the resulting detail.
  After that correction, the focused App suite passed 23 tests.
- Reviewer P2 preservation correction: optional provenance fields now serialize,
  display and validate for ORIGINAL and EXTERNAL alike. No-op/title-only roundtrip
  and UI-save regressions preserve ORIGINAL metadata; the browser edit flow fills
  ORIGINAL author Ana and asserts it survives later saves. Final `npm test` passed
  all 86 cases, and `npm run build` passed typecheck and production build.
- Coordinator reported the complete real-API browser run passed all six
  desktop/mobile cases, then the two corrected edit/confirm cases passed again
  after the provenance correction. The feature record owns integrated evidence.
- Independent architect/reviewer closure and browser evidence belong in the
  [feature record](../../features/recipe-edit-confirm.md); this note does not close
  the quality gate.

## Handoff and temporary inventory

- Integrated browser and independent reviews passed. The
  [feature record](../../features/recipe-edit-confirm.md) owns final delivery evidence;
  no frontend action remains.
- No task-owned scratch files, extra ignored results or live validation processes
  remain. The failed browser attempt used `scripts/with-temp.sh` and cleaned its
  temporary directory. Existing `node_modules`, reusable caches, lockfile and
  production `dist` build artifacts are retained as necessary project artifacts.
