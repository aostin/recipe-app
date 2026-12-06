# Engineering quality gate

Applies to implementation and review within the user-approved scope. This is an
agent workflow requirement, not a CI check or a guarantee that defects cannot escape.

## Before implementation

The coordinator involves architect for significant changes before proposing the design
for user approval. Architect checks responsibility boundaries, domain invariants,
access patterns, consistency/concurrency, security boundaries and dependency choices
where affected. Supply relevant alternatives and trade-offs; avoid speculative layers,
patterns or services. User approval still governs product and architecture changes.

## Implementation and independent review

The implementer performs a self-review before requesting independent review:

- Give policy limits, initial state and operational defaults meaningful names and owners.
  Distinguish domain invariants from application limits and infrastructure settings.
  Justify each owner; an input limit does not automatically belong in the domain.
  Avoid global constants collections and constants for obvious arithmetic literals.
- Put invariants in constructors/factories that also protect persistence rehydration.
  Verify duplicated contract constraints and preserve Unicode units at boundaries.
- Keep orchestration, authorization and persistence responsibilities explicit. Check
  affected failure paths and concurrency guarantees, not only successful requests.
- Prefer suitable JDK APIs and existing direct dependencies. Check the actual module's
  dependencies before choosing a utility. A transitive library is not a declared API.
  Compare readability, semantics and maintenance cost before proposing a new dependency;
  preserve the existing user-approval rule for dependency changes.
- Keep helpers proportional to reuse and intent. Java 21's
  `value == null || value.isBlank()` is an accepted null-safe guard. Apache Commons
  `StringUtils.isBlank(value)` is an option when commons-lang3 is an approved direct
  dependency in that module. Do not import Spring, Quarkus or an AWS utility into the
  core for this purpose, add a generic utilities module, or replace it with `trim()`
  without checking whitespace semantics. Repeated business rules deserve an owner;
  repeated simple syntax alone does not justify an abstraction.
- Update affected Markdown/OpenAPI and run the agreed checks. Review own temporary
  artifacts and remove unused ones according to AGENTS.md.

Architect independently checks significant implementation changes against the approved
design, with attention to maintainability and unjustified complexity. Reviewer checks
behavior, security, regression coverage and documentation, and can also raise design
issues. Both inspect affected source and relevant callers/contracts, with file/symbol
references. A summary-only review is explicitly partial and cannot satisfy delivery.
The reviewers do not silently edit implementation or approve their own authored changes.

## Delivery evidence

Record in the feature write-up:

- Design review and implementation review: role, inspected files/symbols and verdict.
- Findings: concrete scenario/impact, blocking or advisory classification, correction
  and re-review outcome. Track unresolved items explicitly; no fabricated findings quota.
- Executed checks and limits; distinguish code inspection from independent test runs.

Correct unresolved correctness, security, contract and material maintainability issues
before presenting a feature as complete. The coordinator resolves routine fixes within
scope; architectural changes go back to the user with evidence. For small changes,
keep evidence brief and justify why a separate design review was unnecessary. For
configuration-only changes, validate configuration and review instructions; Java tests
need not run when executable code and dependencies are unchanged.

## References

- [Working agreement](agents.md)
- [Java 21 String API](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/String.html#isBlank())
- [Apache Commons StringUtils](https://commons.apache.org/proper/commons-lang/apidocs/org/apache/commons/lang3/StringUtils.html#isBlank(java.lang.CharSequence))
