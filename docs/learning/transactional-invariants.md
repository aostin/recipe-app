# Protect the invariant at write time

**Problem.** Checking that an account is ACTIVE and then saving a recipe leaves a
window in which the account can become DELETING. This is a time-of-check to time-of-use
(TOCTOU) race.

**Implementation.** TransactWriteItems combines a ConditionCheck on the ACTIVE
profile with conditional writes of Recipe/META and its ownership marker. Parsing
happens before the transaction. A conflicting profile transition or an existing
item prevents partial recipe creation.

Recipe editing uses the same profile condition plus a conditional replacement of
the canonical recipe: owner, entity, previous lifecycle, private visibility and
expected version must match. Two editors that loaded the same ETag cannot both
replace that version. Confirmation includes corrected content and the lifecycle
transition in one transaction; the ownership marker remains unchanged.

**Decision and trade-off.** DynamoDB enforces the invariant across the items. This
requires transactions, cancellation handling and additional cost compared with
an isolated write. Independent writes would require handling intermediate states
and recovery. A strongly consistent read provides current data at read time; it
does not protect against a later change between that read and the write.

The recipe has two counters with different responsibilities. `version` changes on
every accepted save, including unchanged content, so all saves enforce one write-time
policy. `contentRevision` changes only when normalized culinary content changes;
provenance edits and lifecycle-only confirmation do not invalidate future adaptations.
An ETag transports the version; the database condition enforces optimistic locking.
Full-form replacement avoids partial list-merge semantics but requires rejecting
stale forms rather than automatically retrying them against the current version.
The [two-tab HTTP example](../adr/0004-recipe-edit-confirm.md#etag-and-if-match-step-by-step)
shows the ETag/If-Match exchange and its corresponding conditional database write.

**Practice question.** “What happens if account deletion starts while the model is
parsing the recipe?” Walk through the initial check, race window, final condition
and error response without holding a transaction open across an external call.
Then trace two tabs saving version 2: identify the winner, the rejected condition,
the retained local form and why changing If-Match automatically would lose an edit.
Adaptation invalidation is still future work; the counter semantics are implemented
preparation, not proof that adaptations already exist.

**Evidence.** [Transaction implementation](../../backend/adapters/dynamodb/src/main/java/dev/recipeapp/dynamodb/DynamoRecipeRepository.java)
and [race/atomicity integration tests](../../backend/adapters/dynamodb/src/test/java/dev/recipeapp/dynamodb/DynamoRecipeRepositoryTest.java).
See [ADR 0004](../adr/0004-recipe-edit-confirm.md) and the
[editing delivery record](../features/recipe-edit-confirm.md) for current validation
and review status. These are local DynamoDB checks, not deployed AWS evidence.

[Learning index](../lessons-learned.md)
