# Recipe editing and confirmation / backend

## Goal, scope and ownership

- Status: completed; integrated validation and independent source reviews passed.
  Final checkpoint closure is integrated by the coordinator after specialist handoff.
- Authorization: user explicitly requested feature 1 end to end and delegated routine choices on 2026-12-07; coordinator assigned backend and contract ownership.
- Assigned scope: `backend/**`, `openapi/api-v1.yaml`, this checkpoint. Frontend and shared documentation belong to other agents.
- Scope excludes cloud actions, real authentication/AI, publication, deletion, new dependencies and new recipe fields.

## Checkout and freshness

- Directory: `/home/agustin/projects/recipe-app`; branch `codex/recipe-edit-confirm`.
- Observed base HEAD: `2bd1d45dfbe6576b7c642695d70eaf8aadf7ba10`.
- Current assigned changes: domain aggregate/content/value bounds; application edit service/update port/view/read model; DynamoDB transactional updates/view-bound listing and cursors; HTTP mutations/strict headers/exact decimal parsing; OpenAPI 0.4.0; corresponding tests.
- Recheck actual sources and dirty files on resume; later changes invalidate earlier test evidence.

## Implemented flow and design

HTTP `RecipeResource` parses the full editable replacement and exactly one strong quoted positive-long `If-Match`. `RecipeService.update` reads through the repository port, checks ownership before disclosing version/account state, enforces ACTIVE account and the 65536-byte application budget, asks immutable `Recipe.edit` to construct the next aggregate, then calls the update port. The DynamoDB adapter atomically condition-checks ACTIVE profile and conditionally replaces the canonical recipe using owner/entity/version/prior lifecycle/private visibility. Its ownership marker is untouched. Conditional failures are sanitized through consistent rereads, without an application retry.

`Recipe.Content` owns row/count/order invariants, nested ingredient/step/provenance values own Unicode and numeric bounds, and the aggregate constructor enforces every SAVED row's validity, including persistence rehydration. Every accepted write increments version; only title/ingredients/steps differences increment contentRevision. Normalized BigDecimal quantities compare equivalently despite textual trailing zeros. Confirmation submits corrections and DRAFT-to-SAVED as one transaction rather than two requests.

`RecipeView` owns DRAFT→DRAFT and PRIVATE→SAVED mapping once. The existing native GSI, bounded canonical rechecks, sparse pages and eventual consistency remain; the positional cursor binds the requested view, actor and table. No index migration or new AWS service is introduced.

The editable UTF-8 budget sums normalized title; ingredient rawText/name/unit/notes; step instructions; provenance type/sourceUrl/sourceName/sourceAuthor. Optional strings are length-validated before blank-to-null normalization. Quantities, order numbers, identity, retained original technical text and JSON field names are not counted. Domain field/count limits provide additional bounds. OpenAPI describes these rules.

## Validation and review

- First sandbox run: application/domain behavior tests passed; DynamoDB socket access was blocked (`Operation not permitted`). This was an environment failure, not a passing integration run.
- Escalated `scripts/with-temp.sh bash -c 'cd backend && RECIPE_DYNAMODB_TESTS=true ./mvnw -B -ntp -pl lambdas/api -am test ...'`: PASS, 54 tests, zero failures/errors/skips on the source snapshot before typed RecipeView cleanup and two extra boundary/view tests.
- That run includes actual local DynamoDB two-editor concurrent writes (one success, one VERSION_CONFLICT), profile DELETING after read, unchanged marker, confirmation/list movement and cross-view cursors; HTTP strict body/header/ETag/revision/decimal checks.
- Coordinator-reported final full `RECIPE_DYNAMODB_TESTS=true ./mvnw -B -ntp verify`: PASS, 57 tests, zero failures/errors/skips, including exact 65536/65537-byte and HTTP saved-view additions. The coordinator owns the complete command/environment and packaging evidence in the [feature record](../../features/recipe-edit-confirm.md).
- Architect and reviewer inspected actual sources and reported no blocking backend findings. Both noted advisory duplicate view-to-lifecycle mapping in `RecipeListCursor.encode` and `positionKey`; both now delegate to `RecipeView.lifecycle()`.
- After that advisory correction: `./mvnw -B -ntp -pl adapters/dynamodb -am test -Dtest=RecipeListCursorTest -Dsurefire.failIfNoSpecifiedTests=false`: PASS, 3 cursor tests, zero failures/errors/skips. `git diff --check -- backend openapi`: PASS. No broader rerun is needed for this delegation-only cleanup; final integration evidence remains with the coordinator.
- No real AWS, IAM, production Cognito/Bedrock, cloud deployment, load test or physical-device accessibility certification was executed.

## Handoff and cleanup

- Coordinator completed full verification and integrated source reviews; the
  [feature record](../../features/recipe-edit-confirm.md) owns final browser,
  documentation and Git handoff evidence. No backend action remains.
- Temporary logs were written only through `scripts/with-temp.sh` and are removed by the wrapper. No persistent server process was started. Test-owned DynamoDB tables are deleted by teardown; the pre-existing local database is preserved.
- Maven target outputs/reports remain as required build/test artifacts; no user files or another agent's edits were removed.
