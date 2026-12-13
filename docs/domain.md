# Domain and invariants

The [historical requirements](requirements-source-v1.3.txt) describe the broader
MVP. Current delivery evidence belongs to the linked feature records.

## Owned private recipes

A new recipe is DRAFT/PRIVATE, with one server-controlled owner, version 1 and
contentRevision 1. Original technical rawText is immutable and excluded from HTTP
detail; Ingredient.rawText is a separate, editable ingredient description.
Identity and creation time cannot be changed through the editor.

[Editing and confirmation](features/recipe-edit-confirm.md) add an explicit
DRAFT/SAVED lifecycle, independent of visibility. PUT preserves lifecycle; confirm
accepts corrected content and changes a draft to SAVED atomically. Saved recipes
remain editable and private. Constructor validation also protects persisted-state
rehydration: unknown lifecycle is not silently treated as a draft.

A draft can have an empty title, no ingredients/steps, or incomplete rows. A SAVED
recipe needs a nonblank title, at least one valid ingredient and step, and validity
of every included row. An ingredient needs nonblank rawText or a name; every saved
step needs a nonblank instruction. Orders are consecutive positions starting at 1.
Optional blank strings normalize to null; quantities normalize decimal trailing
zeros before equality comparison. ORIGINAL/EXTERNAL provenance is preserved;
EXTERNAL source URLs remain optional while private and are never downloaded.

The domain owns bounded ingredient/step lists and value limits. The application
owns the aggregate editable UTF-8 input budget; OpenAPI documents the wire bounds.
Neither domain nor application imports frameworks, HTTP, CDI or AWS SDKs.

## Revisions and conditional writes

Every accepted mutation, including a save of unchanged content, increments version
and sets updatedAt. Only changes to normalized title, ingredients or steps increment
contentRevision. Provenance-only edits and lifecycle-only confirmation do not.
A stale If-Match cannot overwrite a newer recipe; there is no automatic version retry.

Creation atomically checks an ACTIVE profile and writes recipe plus ownership
marker. Updates atomically check ACTIVE plus recipe owner, entity, expected version
and allowed lifecycle; the existing ownership marker remains unchanged. Profile
checks before the transaction improve error reporting but do not replace write-time
conditions. Markers are an adapter detail, not domain entities.

Only owners can read private detail or mutate content. Missing and foreign recipes
are indistinguishable. Local development identity and parsing remain simulations.

## Private catalog

The collection has DRAFT (DRAFT/PRIVATE) and PRIVATE (SAVED/PRIVATE) views. It requires
an ACTIVE account and returns thin summaries. Reading does not change revisions.
Index/cursor mechanics belong to the adapter; cursors are bound to owner, table
and view. Canonical reads filter stale candidates without filling sparse pages.
See [ADR 0003](adr/0003-private-draft-list.md) and
[ADR 0004](adr/0004-recipe-edit-confirm.md). The index is eventually consistent;
listing is not an atomic snapshot of account state and all recipes.

## Future MVP rules

Publication, deletion, copies and adaptations are not implemented by this feature.
Publication will require complete content, displayName and valid provenance; drafts
cannot be public. Copies will be independent and preserve attribution. A separate
RecipeAdaptation will use contentRevision to detect stale culinary content. Emails
and technical rawText must not appear in public views.
