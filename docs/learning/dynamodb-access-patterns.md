# Design DynamoDB keys around access patterns

**Problem.** We need direct recipe retrieval and a relationship between owner and
recipe that can support future account cleanup.

**Implementation.** One table contains RECIPE#id / META, USER#owner / OWNED_RECIPE#id
and profile items. Detail retrieval uses strongly consistent GetItem with the exact
key. The ownership marker is an additional representation of the relationship,
maintained in the same transaction as the recipe.

**Decision and trade-off.** Single-table design and a denormalized relationship
support these accesses but introduce key conventions, mappings and consistency
obligations. The implemented private draft list uses a native multi-attribute GSI
for owner/state/time ordering, followed by bounded canonical reads. Sorting a limited
ownership-marker page in memory would not produce correct global time ordering.
The extra canonical reads check current ownership/state despite index lag. They
can produce an empty page with a continuation; pagination must follow the query's
last evaluated position, not the last displayed card. This is not a snapshot.
The marker still prepares future cleanup; cleanup itself is not implemented.

**Representation trade-off.** Instant strings with variable fractions are not
reliably sortable by time. Storage uses exactly nine UTC fractional digits. Local
normalization pads the fraction without losing nanoseconds and conditionally updates
only that field, preserving the logical Instant, content and both revisions.

**Practice question.** “Which queries do you need before choosing the keys?” Explain
how owner listings or a public catalog would affect keys, indexes and write costs.

**Evidence.** [Keys, markers and GetItem](../../backend/adapters/dynamodb/src/main/java/dev/recipeapp/dynamodb/DynamoRecipeRepository.java)
and [listing ADR and alternatives](../adr/0003-private-draft-list.md).

[Learning index](../lessons-learned.md)
