# Ports and adapters isolate business logic from infrastructure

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

**Evidence.** [Application service](../../backend/application/src/main/java/dev/recipeapp/application/RecipeService.java),
[repository port](../../backend/application/src/main/java/dev/recipeapp/application/RecipeRepository.java),
[DynamoDB adapter](../../backend/adapters/dynamodb/src/main/java/dev/recipeapp/dynamodb/DynamoRecipeRepository.java),
[composition root](../../backend/lambdas/api/src/main/java/dev/recipeapp/api/RecipeWiring.java).

[Learning index](../lessons-learned.md)
