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

Read the relevant topic below rather than loading every lesson. The original
heading anchors remain here for existing inbound links; each topic owns its content.

## 1. Ports and adapters isolate business logic from infrastructure

Read [Ports and adapters isolate business logic from infrastructure](learning/ports-and-adapters.md).

## 2. Protect the invariant at write time

Read [Protect the invariant at write time](learning/transactional-invariants.md).

## 3. Design DynamoDB keys around access patterns

Read [Design DynamoDB keys around access patterns](learning/dynamodb-access-patterns.md).

## 4. Authentication and resource authorization are separate decisions

Read [Authentication and resource authorization are separate decisions](learning/authentication-and-authorization.md).

## 5. Different test layers prove different things

Read [Different test layers prove different things](learning/layered-validation.md).

## 6. Contract limits must match the data representation

Read [Contract limits must match the data representation](learning/unicode-contract-limits.md).

## 7. Code modules and deployment units solve different problems

Read [Code modules and deployment units solve different problems](learning/modules-and-deployment-units.md).

## 8. Naming a value is useful when its rule and owner become clear

Read [Naming a value is useful when its rule and owner become clear](learning/rule-ownership.md).

## 9. Cancellation and stale-response protection solve different problems

Read [Cancellation and stale-response protection solve different problems](learning/request-cancellation.md).

## Prepared but not yet demonstrated

version, contentRevision and ETag are initialized. Editing with If-Match and
adaptation invalidation require later features. Real Cognito, IAM, deployment,
cost/operations, cloud GSI operations, Bedrock inference and AI security evaluation are also pending.
Add lessons when meaningful decisions or evidence emerge, without presenting those
capabilities as completed experience.
