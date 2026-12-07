# Cancellation and stale-response protection solve different problems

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

**Evidence.** [Session invalidation](../../frontend/src/app/DevelopmentSession.tsx),
[detail request lifetime](../../frontend/src/features/recipes/RecipeDetailPage.tsx),
[UI race tests](../../frontend/src/app/App.test.tsx) and
[delivery evidence](../features/private-recipe-ui.md).

[Learning index](../lessons-learned.md)
