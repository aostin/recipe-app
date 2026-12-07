# Edit and confirm private recipes

Status: validated locally; independent architecture and reviewer gates passed.
No AWS deployment.

## Goal and behavior

Owners can review and edit existing drafts, save incomplete work, and confirm a
complete recipe as SAVED/PRIVATE. The same editor can correct saved recipes.
Confirmation saves the submitted content and changes lifecycle atomically.
The private catalog gains separate draft and saved views.

Scope excludes publication, deletion, real identity/AI, new recipe fields,
offline storage, dependencies and AWS deployment. Original technical input,
identity and creation time remain immutable.

## Design and references

The user authorized feature 1 on 2026-12-07 and explicitly delegated further
decisions and execution without another approval pause. Alternatives reviewed:
editing drafts only with read-only saved recipes (smaller but prevents corrections),
or one editor for drafts and saved recipes (selected for a complete usable flow).
See [ADR 0004](../adr/0004-recipe-edit-confirm.md) for alternatives and consequences.
The initial architect reviewed baseline sources and design through supplied packets;
that legacy session had no filesystem or execution tools. Concrete policies below settled
the design conditions. This is design evidence, not implementation approval by a
reviewer or proof of working code.

- PUT replaces all editable fields; POST `/{recipeId}/confirm` accepts the same
  complete form and requires a draft. Optional omitted/null values clear fields.
- Mutations require the actual strong ETag in If-Match. Missing/malformed tags
  produce 400; stale versions produce 409 VERSION_CONFLICT. Foreign resources
  remain indistinguishable from missing resources.
- Every accepted save, including a no-op, performs a conditional transaction and
  increments version. Only normalized title/ingredient/step changes increment
  contentRevision. Lifecycle/provenance alone do not.
- The transaction checks ACTIVE profile and recipe owner, entity, previous version
  and allowed lifecycle. It leaves the ownership marker unchanged.
- SAVED requires a nonblank title, at least one valid ingredient and step, and
  validity of every included row. Ingredient text or name must be nonblank;
  steps have consecutive positions. Drafts may retain incomplete rows.
- Value limits belong to domain; a 65,536-byte UTF-8 editable-string budget belongs
  to application. Quantities are positive, at most 999999.999 and have at most
  three fractional decimal places after normalization. OpenAPI defines all bounds.
- The catalog maps view DRAFT to DRAFT/PRIVATE and view PRIVATE to SAVED/PRIVATE.
  Existing bounded index traversal, canonical checks and sparse-page behavior remain.
- The editor retains fields on conflicts, asks before discarding work, disables
  fields during writes, and requires explicit reconciliation after ambiguous failure.
  Navigation/actor changes are guarded; browser unload prompts remain best effort.

Ownership: backend specialist owns backend and OpenAPI; frontend specialist owns
frontend; coordinator owns shared docs and integration. Backend/frontend work can
proceed independently against this contract. Architect and reviewer remain read-only.
Branch: `codex/recipe-edit-confirm`, based on `2bd1d45`.
Implementation commit: `72feace`. Delivery: [draft PR #1](https://github.com/aostin/recipe-app/pull/1)
to main, awaiting the user's manual acceptance; no merge or deployment performed.

## Validation

- Coordinator: `RECIPE_DYNAMODB_TESTS=true ./mvnw -B -ntp verify` from backend:
  **57 tests passed, zero failures/errors/skips**, including 19 application/domain
  behavior, 17 adapter, 20 API and one cleanup-placeholder test. Both JVM Lambda
  ZIPs were built; the cleanup handler remains a rejecting placeholder.
- Coverage includes incomplete-draft round trips, saved-state construction and
  rehydration, normalized quantity/revision semantics, Unicode/row/order/numeric
  bounds and exact 65,536/65,537 UTF-8 limits. Actual local DynamoDB tests exercise
  two concurrent editors (one success, one VERSION_CONFLICT), profile DELETING
  between read/write, unchanged ownership markers and view-bound index pagination.
  HTTP tests cover strict replacement fields, single strong If-Match, ownership,
  stale versions, ETags, saved-list movement and high-precision decimal rejection.
- After the equivalent cursor lifecycle-mapping cleanup, the backend implementer
  ran **3 focused cursor tests successfully**. Coordinator reinstalled/rebuilt the
  API reactor with tests skipped for startup; that is packaging evidence, not
  another test run. The full verify above predates only this equivalent mapping change.
- Frontend implementer: final `npm test` **86 tests passed in six files**;
  `npm run build` passed TypeScript and Vite. Tests include conditional headers,
  atomic confirmation, saved validation, row operations, duplicate-write locking,
  conflicts/ambiguous results, explicit reload/discard, real history cancel/accept,
  actor cancellation, late responses, cross-view continuation, byte boundaries and
  ORIGINAL provenance preservation on no-op/title-only saves.
- Coordinator: `RECIPE_E2E_REAL_API=true ../scripts/with-temp.sh npm run test:e2e`
  from frontend with nvm loaded: **6 passed, none skipped**, desktop 1280×900 and
  mobile 390×844, against the real local API/database. This covers creation into
  the editor, incomplete save, atomic confirmation, saved edit/list, reload,
  owner isolation, canceled actor switch, list pagination/refresh and no horizontal
  overflow. That snapshot preceded the final ORIGINAL-metadata correction.
- After that correction, coordinator reran `npm run test:e2e -- --grep 'create, edit, confirm'`
  with the same real-API environment and wrapper: **2 passed**, desktop and mobile,
  verifying ORIGINAL author metadata survives incomplete save, confirmation and
  a later saved-recipe edit. Unchanged catalog cases were not redundantly rerun.
- Independent reviewer executed the quantity-display regression (**1 passed**, 22
  deliberately filtered) and ORIGINAL provenance regression selection (**5 passed**,
  27 deliberately filtered), through the temporary wrapper. These are targeted
  executions, not a second full-suite run.
- OpenAPI 0.4.0 YAML parsed; **42 local references resolved**. A full OpenAPI semantic
  validator was not run. Local link checks resolved **90 targets in 15 affected
  Markdown files**. `git diff --check` passed.

Initial sandbox socket/bind failures are recorded in worker checkpoints and do not
count as passing integrations. Escalated runs used only loopback services and fake
credentials. Local checks do not prove AWS IAM/deployment, production authentication,
real AI, load/performance, offline operation or manual assistive-device/browser audits.

## Engineering review

Design review: initial architect recommended the shared editor and accepted concrete
contract, bounds, no-op, transaction and UI policies with no remaining material
design issue. This was a supplied-source review, with the access limits above.

Implementation architecture review: a fresh architect with filesystem/exec tools
inspected actual `Recipe`/nested values, `RecipeService`, repository port/read models,
`RecipeView`, Dynamo repository/listing/cursor, HTTP resource/JSON decimal wiring/
problem mapping/OpenAPI, frontend transport/editor/session/router/validation/list
callers, relevant tests and ADR/domain/API/architecture docs. Verdict: **PASS**, no
unresolved blocking architectural finding. The architect inspected tests but did not
execute suites independently. Two material findings were corrected and re-reviewed:
frontend byte accounting now includes provenance type, and server/storage failures
require explicit reconciliation rather than permitting immediate write resubmission.

Independent reviewer inspected actual affected sources, relevant create/get/list and
cleanup callers, contracts, tests and docs. Source verdict: **PASS after corrections**.
It also inspected Surefire evidence rather than claiming an independent Java rerun.
Two P2 findings were corrected and re-reviewed: detail previously hid quantity/unit
without an ingredient name; editor replacement could silently drop valid ORIGINAL
source metadata. Regression tests cover both, and metadata inputs/validation now work
for either source type. The reviewer independently executed the selected regressions.
Both reviewers advised removing duplicated cursor lifecycle mapping; the adapter now
uses `RecipeView.lifecycle()` and the reviewer confirmed view-token binding remains.
Final documentation/evidence review: **PASS**, no unresolved blocking finding.
The reviewer checked the actual feature/ADR/domain/API/architecture/usage/plan/learning
sources and independently confirmed the validation API/frontend ports were closed
while the pre-existing local database remained. Its 1 + 5 targeted regression
executions are distinguished from implementer/coordinator-run full suites above.
The architect also re-inspected the localized detail/provenance/cursor corrections
and final technical explanation: **PASS**, prior architecture verdict retained.
These corrections changed no architecture, dependency or scope, so a separate
design pass was unnecessary. Both originating P2 findings are closed.

The coordinator applied the quality gate: domain owns state/value invariants,
application owns input budget/view policy, adapter owns storage/cursors and HTTP owns
wire parsing. No dependency, service, generic constants dump or deployable was added.
The final browser follow-up passed. All known synthetic recipe/marker rows were
deleted by passing test teardown; only `recipe-app-local` remains. Temporary logs,
the standalone Unicode probe and Playwright traces/results used `with-temp` and
were removed. Both browser-owned Vite servers and the validation API were stopped.
No reviewer/worker scratch files or live validation processes remain. Maven/Node
outputs, installed artifacts and reusable caches are retained. The pre-existing
database process, user recipes, profiles, daily note and `export` were preserved.
After validation cleanup, the coordinator separately started the API on 8080 and
frontend on 5173 for the user's requested manual testing. These are intentionally
retained development runtimes, not test-owned temporary processes. They use the
preserved local database and the documented fake identity/parser.

## Usage and limitations

Start the API and frontend using the [root README](../../README.md), open
`http://127.0.0.1:5173/recipes` and select User A. Existing drafts open their detail;
choose `Editar receta`. A new draft now opens the editor directly.

1. Add ingredients and preparation steps. Save incomplete work with
   `Guardar borrador`; the recipe stays in Borradores.
2. Complete the title and every included row, then choose `Confirmar receta`.
   It becomes Guardada and remains private. Find it under Guardadas in Mis recetas.
3. Use `Editar receta` on a saved recipe and `Guardar cambios` for later corrections.
4. To explore conflicts, open the editor for the same recipe in two tabs, select
   the same actor in both, save one and then the other. The second keeps its local
   form and offers explicit reload; confirm before discarding those fields.

Only ORIGINAL/EXTERNAL sources and existing editable fields are included. Empty
optional fields clear metadata; source URLs are never fetched. Real authentication,
AI interpretation, publication, deletion, adaptations, offline private storage and
AWS deployment remain pending. The database is the existing in-memory local service;
do not restart it to upgrade this feature. No new index or data reset is required.
Recent list changes may require refresh due to eventual consistency. Browser unload
prompts depend on browser policy; they are not a durable draft-storage mechanism.

## Technical explanation

`RecipeEditPage` loads canonical detail and its actual ETag, builds an in-memory form,
and calls `updateRecipe` or `confirmRecipe`. Reusable `RecipeEditor`, `IngredientRow`
and `StepRow` use shared field/button/panel primitives. Form quantities remain strings
until validation, so blank is not converted into zero and invalid text is not rounded.
Field limits and Java-compatible blank handling assist the user; backend validation
remains authoritative. Detail renders quantity/unit with structured name or free-text
fallback rather than hiding values for ingredients without a name.

`RecipeResource` parses strict editable JSON and one strong quoted If-Match, then
delegates to `RecipeService.update`. `JsonNumberConfiguration` preserves decimal
precision before checking quantity bounds; accepting a rounded double first could
otherwise hide an invalid fractional value. The service authorizes ownership before
disclosing version, checks ACTIVE account and the application UTF-8 budget, then
asks immutable `Recipe.edit` to construct the next aggregate. `Recipe.Content` and
nested values validate row counts, order, Unicode lengths and quantities. The aggregate
constructor also protects SAVED invariants during persisted-state rehydration.

The `RecipeRepository` port keeps application independent of AWS. Its DynamoDB
implementation transacts an ACTIVE profile check with a conditional canonical Put.
Both conditions apply at write time; earlier reads are not the locking guarantee.
The conditional Put checks owner/entity/expected version/prior lifecycle/private
visibility and leaves the ownership marker unchanged. Two concurrent editors of
one version cannot both overwrite it. No-op saves still use that transaction and
advance version. Normalized culinary equality controls contentRevision separately
from provenance and lifecycle, preparing future adaptation invalidation without
claiming adaptations exist. Sanitized failures never return private data or SDK text.

`RecipeView` owns DRAFT/PRIVATE-to-lifecycle mapping. `DynamoRecipeListing` and
`RecipeListCursor` reuse the existing native GSI with view-bound positions and
canonical owner/state/time checks. This retains bounded reads, sparse pages and
eventual consistency rather than promising a snapshot.

The router uses its existing data-router facilities for dirty SPA/history blocking.
`useUnsavedChanges` also guards actor changes and beforeunload. Session invalidation
remains synchronous after consent; abort and session/route checks reject late responses.
Fields and submissions lock while writing. Conflicts, malformed responses, transport
errors and potentially ambiguous server/storage failures keep the form and block
another write until explicit reload. Cancelling fetch cannot roll back a server write.
There is no browser persistence, automatic merge or mutation retry.

This extends the implemented ports/adapters and Repository patterns, with optimistic
concurrency and transactional invariants. It does not introduce a CQRS framework,
new deployable or cloud service. Full replacement is simpler than PATCH list merges;
atomic confirmation avoids a successful PUT followed by failed confirmation. Manual
reconciliation adds user effort but avoids silently discarding another editor's work.

Source entry points: [domain](../../backend/domain/src/main/java/dev/recipeapp/domain/Recipe.java),
[application service](../../backend/application/src/main/java/dev/recipeapp/application/RecipeService.java),
[DynamoDB repository](../../backend/adapters/dynamodb/src/main/java/dev/recipeapp/dynamodb/DynamoRecipeRepository.java),
[HTTP resource](../../backend/lambdas/api/src/main/java/dev/recipeapp/api/RecipeResource.java),
[editor lifecycle](../../frontend/src/features/recipes/RecipeEditPage.tsx),
[reusable editor](../../frontend/src/features/recipes/RecipeEditor.tsx) and
[navigation guard](../../frontend/src/app/useUnsavedChanges.ts).

## Relevant learning

The existing [transactional invariants lesson](../learning/transactional-invariants.md)
now explains conditional edits and why version/contentRevision have separate roles.
