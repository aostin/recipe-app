# API v1: private drafts

Technical contract: [OpenAPI 0.3.0](../openapi/api-v1.yaml). Local implementation
and evidence: [create/read](features/private-recipe-draft.md) and
[listing](features/private-recipe-list.md). Cognito and Bedrock are not integrated.
Editing, confirmation and publication endpoints do not exist yet.

## Operations

| Method and path | Result |
| --- | --- |
| GET /api/v1/status | 200 process status, without querying DynamoDB |
| POST /api/v1/me/recipes/from-text | 201 DRAFT/PRIVATE, Location and ETag |
| GET /api/v1/me/recipes | 200 bounded page of the actor's private drafts, no-store |
| GET /api/v1/me/recipes/{recipeId} | 200 own private detail and ETag |

Creation accepts nonblank text, at most 20,000 Unicode code points, and optional
source. Omitted source means ORIGINAL. EXTERNAL accepts an optional HTTP/HTTPS URL
while DRAFT; the server does not download it. INTERNAL_COPY is reserved for a future
copy operation. Unknown body fields, including ownerId/lifecycle/visibility, are
rejected. The server derives ownership from identity. Detail excludes technical
Recipe.rawText; Ingredient.rawText is separate ingredient text.

## Collection contract

`GET /api/v1/me/recipes?view=DRAFT&limit=20&cursor=...`

- Only DRAFT is supported; omitted view defaults to it. PRIVATE/PUBLIC views are
  not implemented. Empty, unknown or repeated query parameters are rejected.
- limit is 1–50, default 20. It bounds evaluated index candidates, not a promised
  result count. Ordering is updatedAt descending, then recipeId descending.
- Response contains items and nextCursor (string or null). Each item allowlists
  recipeId, title, lifecycle, visibility, sourceType, optional sourceName, createdAt
  and updatedAt. No ownerId, source URL/author, raw text, ingredients, steps or
  revisions are exposed in cards. Incomplete drafts may have an empty title.
- Continue while nextCursor is non-null, including after an empty filtered page.
  Omit cursor to restart. Cursors are bounded/context-bound continuation positions,
  not authorization credentials. Malformed or cross-actor/table cursors return 400.
- GSI1 is eventually consistent. Canonical strongly consistent reads filter stale
  owner/state/identity/timestamp candidates; no unbounded refill is attempted.
  Recent writes may be temporarily absent, and concurrent updates can move items
  between pages. Refresh starts a new traversal; it is not snapshot pagination.
- Listing requires an ACTIVE profile. Its profile and canonical reads are separate
  operations, not a transaction. Success uses Cache-Control: no-store.

Example with the explicitly prepared local development profile:

```bash
curl -i 'http://localhost:8080/api/v1/me/recipes?view=DRAFT&limit=20' \
  -H 'X-Dev-User: dev-user-a'
```

## Local identity and errors

X-Dev-User selects dev-user-a or dev-user-b only in Quarkus dev/test launch modes
and profiles. There is no default user, login or JWT validation. Packaged NORMAL
execution and production reject private requests with 401, including collection
requests. No setting enables the bypass in production.

The fake parser derives only the title. Ingredients/steps remain empty; the
original input is stored technically in DynamoDB. This is not AI extraction.

Application failures use application/problem+json with type, title, status, code,
detail and traceId. Errors contain neither private recipe content nor stack traces.

| HTTP | Code | Meaning |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | Invalid input, JSON, fields or continuation |
| 401 | UNAUTHENTICATED | Missing/unsupported identity |
| 404 | NOT_FOUND | Missing or foreign private detail, indistinguishable |
| 409 | PROFILE_REQUIRED | No application profile |
| 409 | ACCOUNT_DELETING | Account deletion in progress |
| 409 | ACCOUNT_INACTIVE | Inactive account |
| 503 | STORAGE_UNAVAILABLE | Persistence unavailable, including an unprepared index |
| 500 | INTERNAL_ERROR | Unexpected failure, without internal details |

Creation initializes version=1 and contentRevision=1. ETag quotes version.
Listing neither changes revisions nor returns ETags for cards. Future mutations
will need If-Match; optimistic update behavior is not implemented yet.
