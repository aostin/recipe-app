# Protect the invariant at write time

**Problem.** Checking that an account is ACTIVE and then saving a recipe leaves a
window in which the account can become DELETING. This is a time-of-check to time-of-use
(TOCTOU) race.

**Implementation.** TransactWriteItems combines a ConditionCheck on the ACTIVE
profile with conditional writes of Recipe/META and its ownership marker. Parsing
happens before the transaction. A conflicting profile transition or an existing
item prevents partial recipe creation.

**Decision and trade-off.** DynamoDB enforces the invariant across the items. This
requires transactions, cancellation handling and additional cost compared with
an isolated write. Independent writes would require handling intermediate states
and recovery. A strongly consistent read provides current data at read time; it
does not protect against a later change between that read and the write.

**Practice question.** “What happens if account deletion starts while the model is
parsing the recipe?” Walk through the initial check, race window, final condition
and error response without holding a transaction open across an external call.

**Evidence.** [Transaction implementation](../../backend/adapters/dynamodb/src/main/java/dev/recipeapp/dynamodb/DynamoRecipeRepository.java)
and [race/atomicity integration tests](../../backend/adapters/dynamodb/src/test/java/dev/recipeapp/dynamodb/DynamoRecipeRepositoryTest.java).

[Learning index](../lessons-learned.md)
