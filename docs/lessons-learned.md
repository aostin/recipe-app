# Lessons learned

A curated collection for engineering interview preparation through this project.
Each entry connects a real decision or failure to an explanation or practice prompt.
This is not a changelog or a list of questions attributed to a particular company.
Exercises are proposals, not implemented capabilities or approval to expand scope.

## Maintenance policy

Add content only when it helps explain or defend an engineering decision. Deepen
existing entries instead of duplicating concepts; omit routine changes and filler.
Distinguish local evidence, simulations and actual AWS experience. A feature may
be completed without adding a new lesson.

## 1. Ports and adapters isolate business logic from infrastructure

**Problem.** Creating and retrieving recipes requires persistence and parsing, but
business rules should not depend on DynamoDB, HTTP or a future AI provider.

**Implementation.** RecipeService receives RecipeRepository, RecipeTextParser,
Clock and an identifier supplier through its constructor. DynamoRecipeRepository
implements the persistence port. RecipeWiring composes these dependencies through
CDI at the application boundary. The core imports neither Quarkus nor AWS. Recipe
is an immutable record with defensive list copies and invariants for the implemented
draft scope.

**Decision and trade-off.** Dependency inversion and the Repository pattern make
use cases testable without infrastructure, at the cost of maintaining interfaces
and mappings. A single application class handles creation and retrieval for this
small flow; the scope does not require a separate class for every operation.

**Interview explanation.** “The core defines the contracts it needs, infrastructure
implements them, and the composition root connects them. I can test policy without
starting HTTP or a database.”

**Practice.** Explain what replacing DynamoDB with PostgreSQL would change without
assuming queries and transaction semantics can be translated mechanically.

**Evidence.** [Application service](../backend/application/src/main/java/dev/recipeapp/application/RecipeService.java),
[repository port](../backend/application/src/main/java/dev/recipeapp/application/RecipeRepository.java),
[DynamoDB adapter](../backend/adapters/dynamodb/src/main/java/dev/recipeapp/dynamodb/DynamoRecipeRepository.java),
[composition root](../backend/lambdas/api/src/main/java/dev/recipeapp/api/RecipeWiring.java).

## 2. Protect the invariant at write time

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

**Evidence.** [Transaction implementation](../backend/adapters/dynamodb/src/main/java/dev/recipeapp/dynamodb/DynamoRecipeRepository.java)
and [race/atomicity integration tests](../backend/adapters/dynamodb/src/test/java/dev/recipeapp/dynamodb/DynamoRecipeRepositoryTest.java).

## 3. Design DynamoDB keys around access patterns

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

**Evidence.** [Keys, markers and GetItem](../backend/adapters/dynamodb/src/main/java/dev/recipeapp/dynamodb/DynamoRecipeRepository.java)
and [listing ADR and alternatives](adr/0003-private-draft-list.md).

## 4. Authentication and resource authorization are separate decisions

**Problem.** A client could submit another ownerId or request someone else's private
recipe. UI controls do not enforce backend access rules.

**Implementation.** The creation payload does not accept ownerId; the server derives
it from the actor context. RecipeService checks ownership on retrieval. Missing and
foreign private recipes return the same 404 apart from traceId, avoiding confirmation
that someone else's content exists.

**Decision and trade-off.** Current identity is an explicit simulation with two
local users, restricted by profiles and LaunchMode. A packaged application rejects
it even with profile dev. This supports local testing while preventing accidental
use of the bypass in normal execution. Real Cognito/JWT authentication is pending.
The 404 preserves privacy but requires internal diagnosis without leaking private
details to the API caller.

**Practice question.** “Is a valid JWT enough?” Explain the difference between
identifying a caller and deciding which resources they may read or modify.
Production identity-provider integration has not yet been demonstrated here.

**Evidence.** [Identity guards](../backend/lambdas/api/src/main/java/dev/recipeapp/api/DevIdentity.java),
[application authorization](../backend/application/src/main/java/dev/recipeapp/application/RecipeService.java),
[production-profile test](../backend/lambdas/api/src/test/java/dev/recipeapp/api/ProductionIdentityTest.java).

## 5. Different test layers prove different things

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

**Evidence.** [Application tests](../backend/application/src/test/java/dev/recipeapp/application/RecipeServiceTest.java),
[adapter tests](../backend/adapters/dynamodb/src/test/java/dev/recipeapp/dynamodb/DynamoRecipeRepositoryTest.java),
[delivery evidence and commands](features/private-recipe-draft.md).

## 6. Contract limits must match the data representation

**Observed failure.** String.length() counts UTF-16 code units. It rejected 10,001
emoji even though they fit maxLength=20,000 in the contract. substring(0,200) could
split an emoji after 199 letters.

**Correction.** Limits use codePointCount and title truncation uses offsetByCodePoints.
Regression tests cover text, metadata and titles, with additional HTTP verification.

**Decision and trade-off.** Counting code points matches the contract. User-perceived
characters (graphemes, including some emoji sequences) and byte sizes are different
units. They require their own explicit limits if needed. This correction does not
implement grapheme counting.

**Practice question.** “Is your limit measured in bytes, UTF-16 units, code points
or user-perceived characters?” Design boundary cases before limiting user text.

**Evidence.** [Input validation](../backend/application/src/main/java/dev/recipeapp/application/RecipeService.java)
and [title regression test](../backend/lambdas/api/src/test/java/dev/recipeapp/api/RecipeFakeTitleTest.java).

## 7. Code modules and deployment units solve different problems

**Project decision.** A modular monolith shares domain/application and adapters
between an API Lambda and an account-cleanup worker. Shared code is resolved at
build time through Maven; two deployable artifacts do not require microservices.

**Trade-off.** Module boundaries control dependencies. Deployment boundaries can
separate entry points and operational permissions once AWS is configured. Shared
code also couples evolution and requires validating both packages. The worker
remains a placeholder: the ZIPs have been generated, not deployed.

**Practice question.** “What would justify extracting a service?” Reason about
responsibilities, teams, deployment, isolation and measured load. Use this project
as an example of explicit decisions without claiming operational or scaling
experience that has not happened.

**Evidence.** [Architecture](architecture.md) and [local baseline ADR](adr/0001-base-local.md).

## 8. Naming a value is useful when its rule and owner become clear

**Observed issue.** createFromText contained a text limit and two initial revision
literals without names. Tests checked their values, but the first review did not
identify this maintainability issue.

**Correction.** The input limit is an application policy. Recipe.draft establishes
initial domain state and revisions; the domain owns the title invariant, reused
by the fake parser. Source fields have separate named limits even when their
values currently match. Operational timeout defaults remain in infrastructure
wiring as named Duration values.

**Trade-off.** Names and factories reveal intent and reduce inconsistent construction,
but a global constants class or a constant for every zero adds indirection without
clarifying ownership. A named constructor does not by itself establish every domain
invariant: the canonical constructor still validates data used by persistence.
Literal boundary values in tests can independently anchor the external contract.

**Review follow-up.** A dedicated architect now reviews significant designs and their
implementation. Delivery records source scope and correction evidence; summary-only
review cannot close the gate. This adds independent scrutiny, not a guarantee of zero
defects. Prefer JDK APIs or justified existing dependencies: shortening a clear null/blank
guard alone does not justify a new library or a generic utilities layer.

**Practice question.** “Is this number a domain rule, application policy, transport
constraint or operational setting, and who should be allowed to change it?” Explain
why two equal values may deserve different names and why tests do not replace a
design review.

**Evidence.** [Application policy](../backend/application/src/main/java/dev/recipeapp/application/RecipeService.java),
[domain factory and constraints](../backend/domain/src/main/java/dev/recipeapp/domain/Recipe.java),
[operational defaults](../backend/lambdas/api/src/main/java/dev/recipeapp/api/RecipeWiring.java).

## 9. Cancellation and stale-response protection solve different problems

**Problem.** A private recipe request may resolve after the user switches accounts
or opens another recipe. Aborting a fetch does not revoke a promise that has already
resolved, nor undo a creation that committed on the server.

**Implementation.** The local frontend session invalidates its identity synchronously
before committing an actor change. Keyed workspaces clear private screen state;
pending handlers check session identity, abort signals and route generations before
displaying results. A separate in-flight guard prevents concurrent create requests.
There is no automatic POST retry after a transport failure.

**Decision and trade-off.** Explicit guards add lifecycle code, but make the privacy
boundary testable without introducing a shared query cache for two operations.
AbortController remains useful for cancellation; it is not the authorization boundary.
The backend still checks ownership. Unit tests deliberately resolve a mock after
cancellation to exercise the stale-response case.

**Practice.** Explain the difference between aborting the browser request, ignoring
its result and rolling back a database transaction. Propose how idempotency keys
could address uncertain creation outcomes; they are not implemented in this delivery.

**Evidence.** [Session invalidation](../frontend/src/app/DevelopmentSession.tsx),
[detail request lifetime](../frontend/src/features/recipes/RecipeDetailPage.tsx),
[UI race tests](../frontend/src/app/App.test.tsx) and
[delivery evidence](features/private-recipe-ui.md).

## Prepared but not yet demonstrated

version, contentRevision and ETag are initialized. Editing with If-Match and
adaptation invalidation require later features. Real Cognito, IAM, deployment,
cost/operations, cloud GSI operations, Bedrock inference and AI security evaluation are also pending.
Add lessons when meaningful decisions or evidence emerge, without presenting those
capabilities as completed experience.
