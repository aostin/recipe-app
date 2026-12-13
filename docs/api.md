# API v1: private recipes

Technical contract: [OpenAPI 0.4.0](../openapi/api-v1.yaml). Evidence:
[creation/read](features/private-recipe-draft.md), [listing](features/private-recipe-list.md)
and [editing/confirmation](features/recipe-edit-confirm.md). Consult each feature's
status for current verification. Identity and parsing remain local simulations;
publication and deletion endpoints remain pending.

## Operations

| Method and path | Result |
| --- | --- |
| GET /api/v1/status | 200 process status, without querying DynamoDB |
| POST /api/v1/me/recipes/from-text | 201 DRAFT/PRIVATE, Location and ETag |
| GET /api/v1/me/recipes | 200 bounded page of owned draft or saved summaries, no-store |
| GET /api/v1/me/recipes/{recipeId} | 200 own private detail, ETag and no-store |
| PUT /api/v1/me/recipes/{recipeId} | 200 replaced editable content, preserved lifecycle, new ETag |
| POST /api/v1/me/recipes/{recipeId}/confirm | 200 corrected content and DRAFT to SAVED atomically, new ETag |

Creation accepts nonblank text, at most 20,000 Unicode code points, and optional
source (omitted means ORIGINAL). Unknown fields, including ownerId, lifecycle and
visibility, are rejected. The server derives ownership from identity. Recipe.rawText
is technical input excluded from detail; ingredient rawText is separately editable.
EXTERNAL accepts an optional HTTP/HTTPS source URL while private; no URL is downloaded.

## Replacement and confirmation

Both mutation bodies require title, ingredients, steps and provenance. Arrays replace
existing arrays, including empty arrays; optional omitted/null fields clear previous
values. Identity, original text, timestamps, state and revisions are not editable
body fields. PUT preserves DRAFT/SAVED; confirmation accepts only DRAFT. SAVED needs
a nonblank title, a valid ingredient and step, and no incomplete included rows.
Drafts permit incomplete content. See [domain rules](domain.md) for invariants and
OpenAPI for individual limits, numeric bounds and the aggregate UTF-8 budget.

Use the actual ETag response header as If-Match, for example `If-Match: "2"`.
For a two-tab example and a walkthrough of the HTTP adapter, see
[ETag and If-Match step by step](adr/0004-recipe-edit-confirm.md#etag-and-if-match-step-by-step).
Missing, repeated or malformed headers, weak tags, wildcard and tag lists are 400.
A stale tag is 409 VERSION_CONFLICT, following the product's error convention.
Foreign/missing recipes are 404 without exposing their version. Successful mutations
return full private detail, strong ETag and Cache-Control: no-store. No failed mutation
is automatically retried with another version.

Every accepted mutation increments version, including unchanged content. Culinary
changes increment contentRevision; lifecycle/provenance-only changes do not. Profile
ACTIVE and canonical recipe conditions are checked atomically at write time. Retain
local edits after a conflict; explicitly reload and reconcile before overwriting.
Transport failure may occur after a committed write and requires explicit reload.

## Collection contract

`GET /api/v1/me/recipes?view=DRAFT&limit=20&cursor=...`

- DRAFT is the default view; PRIVATE selects SAVED/PRIVATE. PUBLIC is unsupported.
  Empty, unknown or repeated query parameters are rejected.
- limit is 1–50, default 20. It bounds evaluated index candidates, not a promised
  result count. Ordering is updatedAt descending, then recipeId descending.
- Cards allowlist recipeId, title, lifecycle, visibility, sourceType, optional
  sourceName, createdAt and updatedAt. They omit owner, body and revision fields.
- Continue while nextCursor is non-null, even when items is empty. Omit cursor to
  restart. Malformed or cross-owner/table/view cursors are 400; cursors are positions,
  not authorization credentials.
- The eventually consistent index may temporarily omit new/changed recipes. Strong
  canonical reads filter stale owner/state/identity/timestamp candidates without
  unbounded refill. Concurrent updates can move recipes between pages. Refresh is
  a new traversal, not snapshot pagination.
- Listing requires ACTIVE; its profile and canonical reads are separate operations.
  Collection success uses Cache-Control: no-store.

## Local identity and errors

X-Dev-User selects dev-user-a or dev-user-b only in Quarkus dev/test launch modes.
There is no default user, login or JWT validation. Packaged NORMAL execution rejects
private requests with 401 even when configured with a dev/test profile. The fake
parser derives only a title; users can now fill ingredients/steps manually.

Errors use application/problem+json with type, title, status, code, detail and traceId;
never private recipe content, stack traces or raw SDK messages.

| HTTP | Code | Meaning |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | Invalid JSON, fields, body values, If-Match or continuation |
| 401 | UNAUTHENTICATED | Missing/unsupported identity |
| 404 | NOT_FOUND | Missing or foreign private recipe |
| 409 | VERSION_CONFLICT | Stale conditional mutation |
| 409 | PROFILE_REQUIRED | No application profile |
| 409 | ACCOUNT_DELETING | Account deletion in progress |
| 409 | ACCOUNT_INACTIVE | Inactive account |
| 503 | STORAGE_UNAVAILABLE | Persistence unavailable, including an unprepared index |
| 500 | INTERNAL_ERROR | Unexpected failure, without internal details |

Listing does not return card ETags. Load detail before editing to obtain its current
version header. Real Cognito, Bedrock and AWS deployment remain separate deliveries.
