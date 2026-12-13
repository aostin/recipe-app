# ADR 0004: atomic private-recipe editing and confirmation

Status: accepted design; implementation evidence belongs to the
[feature record](../features/recipe-edit-confirm.md).

## Context

The local application creates incomplete drafts and lists them, but cannot correct
their content or confirm them as saved. Concurrent browser tabs must not silently
overwrite each other, and account deletion must prevent later writes. A response
header alone does not provide either guarantee.

## Decision

Use one full-form editor for DRAFT and SAVED recipes. PUT replaces editable
content while preserving lifecycle; POST confirmation replaces the submitted
content and transitions DRAFT to SAVED in the same write. Identity, original
technical input, creation time and private visibility are not client-controlled.
Saved-state invariants are checked by the domain constructor, including when
persisted data is rehydrated. Draft rows can remain incomplete.

Require a single strong version ETag in If-Match. A transaction checks the ACTIVE
profile and conditionally replaces the canonical recipe using owner, entity,
expected version and allowed lifecycle. The ownership marker does not change.
Every accepted save, including unchanged content, advances version; normalized
culinary changes also advance contentRevision. Provenance and lifecycle changes
alone leave contentRevision unchanged. This provides a single, enforceable write
point for account policy and concurrency, including no-op requests.

Missing/malformed If-Match is 400; stale versions are 409 VERSION_CONFLICT, matching
the product requirements. No failed mutation is retried using a discovered version.
The UI retains submitted fields, requires explicit reconciliation after conflicts
or ambiguous transport outcomes, and disables editing while the write is pending.

Reuse the existing GSI with a second view: DRAFT maps to DRAFT/PRIVATE and PRIVATE
maps to SAVED/PRIVATE. Bind continuations to the view and preserve canonical
authorization checks, bounded sparse pages and eventual-consistency limitations.
No additional AWS service, deployable, dependency or index is introduced.

## ETag and If-Match, step by step

An ETag (entity tag) is an HTTP label for a representation of a resource. In this
application it carries the recipe's version, such as `ETag: "2"`. Other systems
can use different opaque labels; the frontend retains the exact header it receives.
The quotes are part of the HTTP syntax. A strong tag has no `W/` prefix.
See [HTTP entity tags](https://www.rfc-editor.org/rfc/rfc9110.html#section-8.8.3).

Imagine opening the same recipe in two tabs:

| Step | Tab A | Tab B | Stored recipe version |
| --- | --- | --- | --- |
| Open editor | Receives ETag `"2"` | Receives ETag `"2"` | 2 |
| A saves | Sends corrected form and `If-Match: "2"`; succeeds | Still holds version 2 | 3 |
| B saves | Already sees its successful result | Sends `If-Match: "2"`; rejected, local form retained | 3 |

`If-Match` makes a write conditional on a matching representation tag. This app's
client is expressing: apply these edits only if the recipe is still the version
I opened. The database condition enforces that requirement atomically with the
ACTIVE account check; merely adding an ETag response header would not prevent an
overwrite. After a successful save, the response contains the new ETag.
See [HTTP conditional requests](https://www.rfc-editor.org/rfc/rfc9110.html#section-13.1.1).

The existing Recipe App contract reports stale versions as `409 VERSION_CONFLICT`.
HTTP defines `412 Precondition Failed` for a failed If-Match precondition; this
product-specific status choice is preserved by this refactor, not presented as the
general HTTP rule. Missing/malformed tags remain `400 VALIDATION_ERROR` here.

ETags also support HTTP caching, but this private flow uses them for write
concurrency. Its separate `Cache-Control: no-store` header instructs HTTP caches
not to store the request/response. That directive does not replace ownership checks
or guarantee that every component handles private data safely.
See [HTTP no-store](https://www.rfc-editor.org/rfc/rfc9111.html#section-5.2.2.5).

## Reading the HTTP adapter

`RecipeResource` translates HTTP into application commands and maps their results
back to HTTP. It never writes to DynamoDB directly:

1. `create` returns 201 and a Location pointing to the new recipe; `get` returns
   200. Both attach the current version using `.tag(...)`.
2. `update` handles PUT and calls `mutate(..., false)` to preserve lifecycle.
   `confirm` handles POST to `/confirm` and calls `mutate(..., true)` to save the
   submitted corrections and confirm a draft in one application command.
3. `mutate` obtains the server actor, calls `expectedVersion` to validate If-Match,
   parses only editable fields into `Recipe.Content`, and calls `RecipeService.update`.
   It does not trust a client-supplied owner or revision in the JSON body.
4. The service authorizes ownership, checks input/account policy and constructs the
   next immutable recipe. The repository adapter performs the conditional transaction.
5. `.entity(detail(recipe))` sets the allowlisted private JSON body; `.tag(...)`
   creates its quoted ETag; `.header("Cache-Control", "no-store")` supplies the
   caching instruction; `.build()` completes the response.

`expectedVersion` accepts exactly one quoted positive long, for example `"2"`.
It rejects a missing header, weak tag, wildcard, list, invalid number or overflow.
`editable` checks required arrays, field names and JSON types before constructing
domain values; domain constructors remain responsible for recipe invariants.
The [HTTP regression tests](../../backend/lambdas/api/src/test/java/dev/recipeapp/api/RecipeEditResourceTest.java)
exercise these boundaries. `version` supplies the ETag; `contentRevision` has the
separate purpose of tracking culinary changes for future adaptation invalidation.

## Alternatives and consequences

- Editing drafts only makes delivery smaller, but prevents correcting confirmed
  recipes. A shared editor adds saved-state validation and catalog support while
  reusing the same mutation and persistence flow.
- PATCH could reduce request size, but needs field-presence and merge semantics
  for ordered lists and optional-field clearing. Full replacement is simpler for
  this bounded form; If-Match prevents a stale form replacing newer content.
- Saving and then confirming in two requests allows partial success and requires
  conflict recovery between them. Atomic confirmation avoids that intermediate state.
- An isolated conditional recipe write protects version, but cannot atomically
  enforce a separate profile's ACTIVE status. The transaction costs more than an
  isolated write and keeps both conditions enforceable together.
- Automatic merge/retry could reduce manual work but risks overwriting a user's
  intent. Explicit reload discards only after consent and keeps failure semantics clear.

Static value limits and an application-owned UTF-8 input budget keep item sizes
bounded with headroom for retained technical text and storage metadata. Numeric
precision is deliberately narrower than DynamoDB's general numeric capacity so
the browser and Java can exchange supported quantities predictably.

## Validation boundary

Domain, HTTP, actual local DynamoDB concurrency/account conditions and desktop/mobile
browser tests are required by the feature plan. Source reviews must include existing
create/read/list callers and session navigation, not just new mutation methods.
Local verification does not establish production identity, IAM, AWS behavior under
load, deployed integration or reliable browser unload prompts on every device.
