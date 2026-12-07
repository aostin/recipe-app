# Naming a value is useful when its rule and owner become clear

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

**Evidence.** [Application policy](../../backend/application/src/main/java/dev/recipeapp/application/RecipeService.java),
[domain factory and constraints](../../backend/domain/src/main/java/dev/recipeapp/domain/Recipe.java),
[operational defaults](../../backend/lambdas/api/src/main/java/dev/recipeapp/api/RecipeWiring.java).

[Learning index](../lessons-learned.md)
