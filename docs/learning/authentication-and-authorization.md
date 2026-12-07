# Authentication and resource authorization are separate decisions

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

**Evidence.** [Identity guards](../../backend/lambdas/api/src/main/java/dev/recipeapp/api/DevIdentity.java),
[application authorization](../../backend/application/src/main/java/dev/recipeapp/application/RecipeService.java),
[production-profile test](../../backend/lambdas/api/src/test/java/dev/recipeapp/api/ProductionIdentityTest.java).

[Learning index](../lessons-learned.md)
