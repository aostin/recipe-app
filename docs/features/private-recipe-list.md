# Private draft listing: Mis recetas

Status: validated locally; independent architecture and reviewer source reviews passed.

## Goal and behavior

Open the app at `/recipes`, select a development actor and browse their private
drafts. Cards show title (or an untitled-draft fallback), provenance label, optional
source name and update date. Each card opens the existing private detail; creation
and detail both link back to the catalog. Existing creation still opens its detail.

The responsive screen has explicit loading, empty, error/retry, load-more and
refresh states. It loads 20 evaluated candidates per request, deduplicates appended
IDs and shows the number of loaded cards. An empty filtered page can still have
`Cargar más`. Refresh starts a new traversal, replacing previous pages; a failed
append retains loaded cards and its continuation for an explicit retry. Actor
changes clear private results and invalidate late requests. Nothing is persisted
in browser storage. Shared Button, Panel, Badge, Feedback, EmptyState and Icon
components are reused; the recipe card is a reusable recipe-specific component.

Scope excludes editing/confirmation, publishing, deletion, search, a public catalog,
real identity/AI, offline storage, hosting and any AWS deployment. Drafts remain
DRAFT/PRIVATE; existing version/contentRevision semantics do not change.

## Design and references

The user explicitly delegated choices and implementation for the next feature,
overriding the usual design-approval pause for this task. The coordinator selected
the private listing milestone from the existing plan. Architect independently
reviewed actual baseline source and the proposed access pattern before implementation.
Alternatives, costs and consistency limits are recorded in
[ADR 0003](../adr/0003-private-draft-list.md). Contract: [OpenAPI 0.3.0](../../openapi/api-v1.yaml),
[API notes](../api.md), [architecture](../architecture.md).

Responsibilities: architect design/implementation review; backend and frontend
specialists supplied source suggestions for their respective modules; coordinator
integrated code, tests, local setup, contract and docs; independent reviewer checks
behavior, maintainability, tests and documentation. No infrastructure or AI-security
implementation was needed. Specialists had no filesystem/execution tools in this
session, so source suggestions/reviews use explicitly relayed source snapshots.
The coordinator ran all commands. Shared files were integrated sequentially.
Branch: `codex/private-recipe-list`; no remote or PR exists.

## Validation

- `RECIPE_DYNAMODB_TESTS=true ./mvnw -B -ntp verify` from backend: **41 tests passed,
  none skipped**, including real local-index pagination (20 + 3), nanosecond order,
  equal-time ID tie breaking, cross-owner cursor rejection, HTTP summary allowlist,
  invalid/unknown/repeated query parameters and production identity rejection.
  Both JVM Lambda ZIPs built; the cleanup handler remains a rejecting placeholder.
- Frontend: **46 unit/component tests passed**, TypeScript/build passed. Tests
  cover empty pages with continuation, append deduplication/retry, refresh versus
  an in-flight append, actor switching, unmount and malformed API responses.
- `PYTHONDONTWRITEBYTECODE=1 python3 scripts/test_local_setup.py`: **7 tests passed**,
  including lossless nanoseconds, ownership-query pagination and conflict rejection.
- `PYTHONDONTWRITEBYTECODE=1 RECIPE_DYNAMODB_TESTS=true python3 scripts/test_local_setup_integration.py`:
  **1 test passed** against a unique old-schema local table. Setup ran twice,
  added GSI1, preserved the whole recipe except timestamp representation and
  preserved a DELETING profile. The isolated table was removed in `finally`.
- `RECIPE_E2E_REAL_API=true ../scripts/with-temp.sh npm run test:e2e` from frontend:
  **6 browser tests passed**, no skips, desktop 1280×900 and mobile 390×844.
  The new list case creates 21 unique drafts per viewport and checks pagination,
  refresh, detail/back navigation, actor isolation and no horizontal overflow with
  long provenance names. All known synthetic recipe/marker rows were removed in
  `finally`; Playwright's temporary server/results were removed by the wrapper.
- OpenAPI YAML parsed and local references resolved. A full OpenAPI semantic
  validator was not run.
- Final inventory: `git diff --check` passed and `git status --short --untracked-files=all`
  inspected. Only `recipe-app-local` remains in DynamoDB Local; all isolated test/probe
  tables were removed. Known synthetic browser rows were removed by the passing
  cleanup blocks. No Python bytecode or browser result directories were left by
  these runs. Wrapper logs/results were cleaned; useful Maven/Node caches and build
  outputs retained. The pre-existing untracked `export` file was untouched.
  The API and Vite servers started for this delivery were stopped after the user
  reported finishing manual testing. The pre-existing DynamoDB process/data remain.

Tests caught two adapter-boundary issues before delivery: explicitly passing an
empty `ExclusiveStartKey` is rejected by DynamoDB Local; the builder now omits it
on the first page. Quarkus `@QueryParam` turned an explicit empty query value into
null; the resource now reads the decoded query map so `view=`, `limit=` and
`cursor=` are rejected rather than silently defaulted. Integration/HTTP regressions
pass after those corrections. No diagnostic cursor logging remains.

Local verification does not prove IAM, API Gateway/Cognito, cloud index limits,
backfill latency/cost, load performance, or LLM interpretation. The GSI is eventually
consistent and pagination is not a snapshot. Real screen-reader/manual-device
audits and deployed browser integration have not been performed.

## Engineering review

The coordinator applied [the quality gate](../engineering-quality.md): application
owns page/cursor input limits; domain remains unchanged; adapter owns index schema,
cursor encoding and timestamp representation; operational polling defaults belong
to local setup. No new dependency or generic constants module was added.

Architect design review: actual RecipeService/Repository/domain/wiring excerpts,
HTTP baseline, table/marker setup, frontend session callers, requirements and local
native-index probe reviewed. Verdict: proceed with bounded queries, canonical
reconciliation, strict contextual cursors and lossless conditional migration.
Architect implementation review: passed on supplied actual source snapshots of
RecipeRepository/RecipeService.listDrafts/RecipeSummary/RecipePage;
DynamoRecipeRepository/Listing/Schema/ListCursor; collection resource/mapping,
identity/wiring and OpenAPI; local-setup normalization/index setup and migration
test; frontend page/card/API/session/router/race tests; ADR and affected doc text.
No blocking findings. Design concerns about bounded sparse traversal, canonical
authorization, precise conditional normalization and cursor context were resolved
in the inspected implementation. This was source inspection, not direct filesystem
access or independently executed tests. Nonblocking advice: measure sequential-read
latency/cost before an AWS rollout and require a compatible local index engine.
Independent reviewer: approved within the supplied source scope, no unresolved
blocking findings. Inspected application/repository additions, listing and complete
cursor codec, HTTP/OpenAPI, migration/index setup, frontend page/card/request/session
lifecycles, responsive CSS additions, selected test assertions and documentation
excerpts. The reviewer requested the complete cursor implementation before closing
its security boundary; after inspecting decode/encode/validation/payload/context-key
construction and exception handling, that source gap was closed. Both reviewers
explicitly performed bounded source-snapshot reviews without repository access or
independent command execution. Test counts and cleanup evidence are coordinator-run,
not specialist executions. No material finding remains unresolved.

## Usage and limitations

Run `python3 scripts/local-setup.py` against the existing local database before
starting the updated API; it adds GSI1 without replacing the table or profiles.
The native multi-attribute index requires a supporting DynamoDB Local version;
the installed container passed Java integration and setup migration tests. Older
images may reject the schema; incompatibility must not be resolved by deleting data.
Existing local timestamps are normalized conditionally through ownership markers.
If setup reports concurrent modification, rerun it after the writer stops; no
conflicting update is overwritten. Do not restart the in-memory container to migrate.

Start the API and frontend using the [root README](../../README.md), open
http://127.0.0.1:5173/recipes and select User A. Create a draft, return to Mis recetas
and open it from its card. Switch to User B to check isolation. Refresh if an index
update is still propagating. Reloading clears actor selection. A static production
build deliberately disables private operations until real authentication exists.

## Technical explanation

`RecipeListPage` calls `listRecipes` through native fetch. `RecipeResource.list`
validates HTTP query shape, derives identity and delegates to `RecipeService.listDrafts`.
The service validates application policy and the ACTIVE account, then calls the
`RecipeRepository` port. `RecipeSummary` and defensive `RecipePage` are thin read
models; they contain neither raw input nor ingredients/steps. The HTTP mapper
explicitly allowlists fields and sends `Cache-Control: no-store`.

`DynamoRecipeRepository` delegates the access pattern to `DynamoRecipeListing`.
One descending KEYS_ONLY GSI query locates candidates; at most 50 strongly
consistent canonical summary reads check identity, owner, state and timestamp.
The query's LastEvaluatedKey becomes a validated context-bound continuation through
`RecipeListCursor`. Filtering never scans or loops to fill a page. An ACTIVE profile
check and individual canonical reads are not an atomic snapshot.

This extends existing ports/adapters and Repository patterns. It uses a separate
read model without introducing a CQRS framework, event sourcing or a new deployable.
The native index avoids synthetic fields but adds index/write and canonical-read
costs. Nine-digit UTC storage timestamps preserve correct lexical time order and
nanoseconds; HTTP continues returning the same logical Instant.

The frontend's generation/session checks reject responses after refresh, navigation
or actor changes; AbortController additionally cancels work. Refresh may supersede
an append, while append requests are serialized. Backend owner checks remain the
authorization boundary. More details: [ADR](../adr/0003-private-draft-list.md),
[API contract](../../openapi/api-v1.yaml), [frontend usage](../../frontend/README.md).

Source entry points: [application service](../../backend/application/src/main/java/dev/recipeapp/application/RecipeService.java),
[listing adapter](../../backend/adapters/dynamodb/src/main/java/dev/recipeapp/dynamodb/DynamoRecipeListing.java),
[cursor codec](../../backend/adapters/dynamodb/src/main/java/dev/recipeapp/dynamodb/RecipeListCursor.java),
[HTTP resource](../../backend/lambdas/api/src/main/java/dev/recipeapp/api/RecipeResource.java),
[list screen](../../frontend/src/features/recipes/RecipeListPage.tsx) and
[conditional local setup](../../scripts/local-setup.py).

## Relevant learning

See [access patterns](../lessons-learned.md#3-design-dynamodb-keys-around-access-patterns)
and [test layers](../lessons-learned.md#5-different-test-layers-prove-different-things).
