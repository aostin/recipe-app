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
