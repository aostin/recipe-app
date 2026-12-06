# Private recipe draft UI

Status: implemented and validated locally, with independent source reviews completed.
Design, dependencies, specialist responsibilities and validation scope approved
by the user on 6 December 2026. Node 24.22.0 / npm
11.19.1 are available through nvm. No AWS deployment is claimed.

## Goal and behavior

Replace the terminal-only workflow with two Spanish, responsive screens:
`/recipes/new` creates a private draft from pasted text and provenance;
`/recipes/{recipeId}` retrieves its read-only detail. A small identifier lookup
supports existing drafts without inventing a list endpoint. Direct navigation and
refresh are supported by the local Vite SPA server.

Development users must be selected explicitly. Changing or clearing the actor
remounts the workspace, clears private form/detail/error state and invalidates
pending work. The selection and recipe content are not persisted in browser storage.
Packaged frontend builds disable private operations; backend identity guards remain
the actual enforcement boundary.

The parser is still simulated: first line as title, empty ingredient/step lists.
The UI shows draft lifecycle and private visibility separately, with honest empty
states. Original source text remains backend metadata, not a detail field. Source
metadata is rendered as text; URLs are neither fetched nor turned into HTML.

## Design and references

Use React/TypeScript/Vite, React Router and native fetch with a fixed-loopback Vite
development proxy. The browser requests relative `/api` URLs. The existing
[OpenAPI 0.2.0](../../openapi/api-v1.yaml), [API semantics](../api.md) and
[local draft decision](../adr/0002-private-draft-local.md) remain unchanged.
No Java domain model is generated or reproduced in TypeScript.

React Router satisfies the canonical detail-URL requirement. Native fetch was
chosen over TanStack Query because these two operations do not yet need a shared
server-state cache. CSS is maintained locally rather than introducing a component
framework. Accessible shared primitives support both screens without creating a
general-purpose design-system layer.

The approved frontend specialist had no filesystem/shell tools, so the coordinator
implemented `frontend/` instead. The coordinator also owns root documentation.
Architect and reviewer retain independent read-only review responsibilities.
Branch: `codex/private-recipe-ui`. There is no remote or PR; no merge is claimed.

## Technical explanation

The request flow is route → recipe screen → HTTP adapter → existing API → existing
application and DynamoDB adapter. The frontend consumes HTTP DTOs; it does not
decide authorization or add backend business operations.

| Source | Responsibility |
| --- | --- |
| [App](../../frontend/src/app/App.tsx) | Canonical routes, shell, local actor selector and production boundary |
| [DevelopmentSession](../../frontend/src/app/DevelopmentSession.tsx) | In-memory actor identity and synchronous request-generation invalidation |
| [NewRecipePage](../../frontend/src/features/recipes/NewRecipePage.tsx) | Form state, duplicate-submit guard, creation and navigation using the returned recipe ID |
| [RecipeDetailPage](../../frontend/src/features/recipes/RecipeDetailPage.tsx) | Loading, read-only detail, safe retry of GET and route-response lifetime |
| [RecipeLookup](../../frontend/src/features/recipes/RecipeLookup.tsx) | Reusable existing-draft lookup on both screens |
| [HTTP boundary](../../frontend/src/shared/api/recipes.ts) | Relative fetch, no-store, contract DTO checks, actor header and Problem decoding |
| [Form validation](../../frontend/src/features/recipes/validation.ts) | Transport-level feedback matching code-point limits and omission of optional blank provenance |
| [Shared components](../../frontend/src/shared/components) | Buttons, field labels/descriptions/errors, panels, badges, feedback and empty states |
| [Styles](../../frontend/src/app/styles.css) | Shared tokens, fluid grids, touch-sized controls and mobile breakpoints |

Composition keeps primitive UI independent of recipe policy. Form data remains
feature-local. Dependency direction keeps the session consumer separate from the
HTTP DTO boundary; shared components do not import application screens.

AbortController saves unnecessary work but cannot guarantee that an already-resolved
promise will not update state. A session identity check invalidates results before
React commits an actor change; keyed workspaces reset content. Detail requests also
check route generations and current IDs. These controls complement backend owner
checks rather than replacing them.

POST has no automatic retry: a transport failure can occur after persistence commits.
The screen preserves entered text and explains that the creation outcome is unknown.
An in-flight ref closes the interval before React disables the submit button.
GET retries are explicit and safe for this read-only operation.

Input limits mirror OpenAPI using Unicode code points, not UTF-16 `.length` or HTML
`maxLength`. The backend remains authoritative for provenance and domain validity.
Optional blank source fields are omitted because an empty source URL is invalid.

## Validation

Executed so far:

- `npm run build`: TypeScript check and Vite production build passed.
- `npm test`: 34 tests passed after review corrections, including form creation, provenance, API errors,
  duplicate submission, Unicode boundaries, production guards, direct route loading,
  actor/route races with mocks that ignore cancellation, and inert untrusted text.
- npm installation audit reported zero vulnerabilities at installation time. This is
  not a security certification or assurance about future dependency updates.

- `RECIPE_E2E_REAL_API=true npm run test:e2e`, inside the temporary wrapper with
  a temporary Quarkus dev process: four Chromium tests passed, zero skipped.
  Desktop 1280×900 and mobile 390×844 covered labels, validation focus, external-source
  fields, no horizontal overflow, real creation through the Vite proxy, private detail,
  canonical URL reload, explicit actor reselection and owner isolation after switching
  to user B. Browser storage remained empty. Both synthetic recipes and ownership
  markers were removed by the tests' conditional cleanup.
- The coordinator inspected full-page new/detail screenshots at both viewports.
  Screenshots, failure-output directories and API logs were under the temporary
  wrapper and removed. Temporary API/Vite processes were stopped. Playwright's
  reusable Chromium/FFmpeg cache is retained under `~/.cache/ms-playwright`.

Browser integration was run before the final exact-enum and safe-message-map
hardening; the final build and all 34 unit tests passed after those changes.
Backend Java tests were not rerun because backend sources and dependencies did not
change. Browser integration exercises the existing API but does not replace its
full suite. Cross-browser, native-device, production-hosting and exhaustive
accessibility testing remain unverified.

## Engineering review

Design review: architect independently inspected coordinator-supplied current-source
snapshots of relevant OpenAPI schemas/operations, `RecipeResource`, `DevIdentity`,
`PrivateRecipeIdentityFilter`, `RecipeWiring`, `Recipe.Provenance`, `RecipeService`,
and relevant architecture/quality/workflow documents. No independent filesystem or
test execution was available. Verdict: suitable for user approval with explicit
session invalidation, no implicit actor, no POST retry, code-point limits, inert
source URLs and canonical routes. Those conditions are part of this implementation.

Architect implementation review: independently inspected supplied current source
for App/DevelopmentSession, both page request lifetimes and complete JSX, RecipeLookup,
HTTP DTO/request validation, transport form validation, shared Button/FormField/
Panel/Feedback/EmptyState/Badge, Vite configuration and structural responsive CSS.
The architect did not inspect every decorative stylesheet rule, run tools/tests or
verify screenshots. Verdict: approved within that bounded source scope, no unresolved
architectural blockers. Re-review inspected RecipeError's uncertain-result handling.

Advisory corrected: `isRecipe` coerced provenance types through `String`, permitting
an array containing ORIGINAL to pass its enum guard. Exact comparisons and a
malformed-response regression now reject it; architect re-review confirmed the fix.
Coordinator self-review also guarded unknown Problem codes with `Object.hasOwn`
and tested prototype-property codes, plus uncertain response-decoding outcomes.

Reviewer implementation review: independently inspected supplied current source
for App/DevelopmentSession, both screens, RecipeLookup/RecipeError, validation,
HTTP DTO/request handling, shared Button/FormField/Panel/Badge/Feedback/EmptyState,
the complete stylesheet, Vite/Playwright configuration and package.json. Compared
the frontend with supplied backend response mapping, RecipeService, parser/provenance
boundaries and OpenAPI schemas. Reviewed selected critical unit-test bodies, the
complete browser-test file, both frontend/feature write-ups and affected root-doc
excerpts. The decorative Icon implementation, remaining test bodies and repository
files not supplied were not inspected. Verdict: approved within the supplied source
scope; no unresolved blocking correctness, security, contract or documentation finding.

Neither specialist had filesystem or test tools. These were independent reviews of
actual supplied source, not reviews of a coordinator summary; tests, visual inspection
and cleanup evidence were produced by the coordinator. The
[engineering quality gate](../engineering-quality.md) is closed for this bounded
delivery with those review/verification limits recorded.

After validation cleanup, the user explicitly requested immediate manual access.
The coordinator started a new Vite server on 127.0.0.1:5173 and Quarkus dev API on
127.0.0.1:8080; both were verified reachable for the user's session. At the user's
subsequent closure request, the coordinator stopped both development processes.
DynamoDB Local remains running to preserve the user's in-memory recipes. These
services are separate from the stopped temporary validation processes; no
user-created recipes are removed by validation cleanup.

The user chose local Git only for this closure. There is no remote or push/PR.
Because the repository had no previous commits, the initial source snapshot includes
the existing project baseline as well as this UI feature. The pre-existing empty
`export` file is excluded without being deleted. Build outputs, node_modules and
the reusable browser cache remain outside version control.

## Usage and limitations

See the [frontend README](../../frontend/README.md) for commands, browser-test setup
and temporary-artifact handling. User documentation in the root README links to it.

This delivery does not add editing, confirmation, list queries, publication, PWA,
real Cognito/Bedrock, cloud hosting or new AWS services. Local Chromium emulation
does not prove native-device behavior, exhaustive accessibility or cross-browser
compatibility. The production build is a validated artifact with private operations
disabled, not a deployed or fully authenticated application.
