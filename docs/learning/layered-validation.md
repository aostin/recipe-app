# Different test layers prove different things

**Problem.** An in-memory repository can model a transaction's intended behavior
without proving DynamoDB expressions or mappings actually work.

**Implementation.** Application tests use fakes, a fixed clock and controlled IDs.
Adapter tests use isolated DynamoDB Local tables to verify round trips, account
states and absence of partial writes. HTTP tests exercise the local Lambda adapter,
contract and access rules. The documented startup command was also checked from WSL.

**Decision and trade-off.** Separating fast tests from integration tests preserves
a short development loop while testing real persistence behavior. Integration tests
require a container and an explicit flag. A green command without that flag skips
relevant tests: report what ran, not just the final status.

**Actual failure.** The suite passed, but the startup command failed because the
parent POM had lost pluginManagement for the quarkus prefix. The operational check
caught a configuration problem that the code tests did not cover.

The list's mocked query tests also passed while real DynamoDB Local rejected the
SDK request's explicit empty start key. Omitting that parameter on the first page
fixed it; real pagination/tie-breaker integration tests now exercise both initial
and continued queries. A mock proves intent, not the service's acceptance of a request.

**Practice question.** “What have you not tested?” DynamoDB Local does not establish
IAM configuration, cloud latency, operational limits or deployed AWS integration.
The Lambda mock does not prove deployed API Gateway/Cognito behavior, and a fake
parser does not evaluate an LLM.

**Evidence.** [Application tests](../../backend/application/src/test/java/dev/recipeapp/application/RecipeServiceTest.java),
[adapter tests](../../backend/adapters/dynamodb/src/test/java/dev/recipeapp/dynamodb/DynamoRecipeRepositoryTest.java),
[delivery evidence and commands](../features/private-recipe-draft.md).

[Learning index](../lessons-learned.md)
