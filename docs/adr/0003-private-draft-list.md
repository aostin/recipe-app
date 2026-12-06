# ADR 0003: Bounded private draft listing

Status: accepted for local implementation. No cloud deployment authorized or performed.

## Context and decision

The next useful step after creating drafts is finding them without retaining their
identifiers. The user delegated the feature's design and implementation choices.
Only the DRAFT/PRIVATE view exists in this delivery. Editing, confirmation, public
catalogs and real authentication remain separate work.

Use the requirements' native multi-attribute `GSI1`: partition attributes
`ownerId`, `lifecycle`, `visibility`; sort attributes `updatedAt`, `recipeId`, in
that order. Projection is `KEYS_ONLY`. Query descending, with all three partition
equalities and a bounded evaluated-candidate limit (default 20, maximum 50).
The current local container and existing Java SDK were tested with this schema;
no dependency upgrade or synthetic index attributes were needed.

Each candidate receives a strongly consistent base-table summary projection.
Require matching owner, canonical identity, entity type, DRAFT/PRIVATE state and
the indexed timestamp. Skip deleted or stale candidates, without refilling the
page. This bounds each request to one index query and at most 50 canonical reads.
The GSI's eventual consistency still permits temporary omissions. These reads
are neither a multi-item snapshot nor a transaction with the profile check.

Serialize stored `updatedAt` in UTC with exactly nine fractional digits. Variable
fractions sort incorrectly as strings across whole-second boundaries. Local setup
visits the two known development owners through their ownership markers, paginates
those queries and conditionally updates only the timestamp representation. It
preserves the Instant, content, version and contentRevision, and fails on concurrent
changes instead of overwriting them. This is a local migration, not an arbitrary
production-data migration. Existing profiles, including inactive ones, are preserved.

Return a versioned, bounded, URL-safe continuation encoding table, actor, DRAFT
view, timestamp and recipe ID. Decode and validate before the index query; derive
all storage keys from those validated fields and the server actor. The token is
unsigned and not an authorization capability. A caller could forge an earlier or
later position within their own partition; owner/state/canonical checks still apply.
Do not treat the opaque encoding as a secret or a snapshot guarantee.

## Alternatives and trade-offs

1. Query ownership markers and sort recipes in memory: reuses existing keys, but
   exact updated-time ordering requires loading an unbounded owner's history.
   Applying a limit before sorting would produce incorrect cross-page ordering.
2. Use synthetic composite GSI attributes: broadly established, but duplicates
   natural data and introduces extra encoding/write obligations. The requested
   native multi-attribute schema works in the installed local stack.
3. Use native GSI discovery plus canonical reads (selected): bounded work and
   current owner/state checks, at the cost of extra reads and potentially short
   or empty pages with a continuation. A covering projection alone would expose
   stale summaries without the current base-table reconciliation.

The frontend must preserve `nextCursor` even for an empty page, deduplicate recipe
IDs when appending, and restart from the beginning on refresh. The displayed count
is loaded cards, not the total number of recipes. Concurrent changes can move
items between pages; refresh is the recovery strategy.

## References

- [Feature and verification](../features/private-recipe-list.md)
- [HTTP contract](../../openapi/api-v1.yaml)
- [AWS multi-attribute keys](https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/GSI.DesignPattern.MultiAttributeKeys.html)
- [AWS global secondary indexes and consistency](https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/GSI.html)

Official documentation informed the schema choice; local tests establish local
behavior only. Terraform, IAM, cloud costs/performance and AWS backfill are unverified.
