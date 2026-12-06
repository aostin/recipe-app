---
name: recipe-architecture
description: Review Recipe App architecture before design approval and verify significant implementations against the approved design, including rule ownership and maintainability.
---

Read AGENTS.md, docs/engineering-quality.md and the affected design/contracts.
Keep review independent and read-only unless implementation is explicitly assigned.

Before design approval, trace the proposed request/data flow and explain responsibility
boundaries, access patterns, invariants, consistency and security where affected.
Compare relevant alternatives and costs without expanding scope or inventing layers.
Keep domain/application free of framework and cloud SDK dependencies and preserve
approved deployment units. Dependencies and architecture departures need user approval.

Before significant delivery, inspect actual changed source plus relevant callers and
contracts. Check named policy values, construction and rehydration invariants, duplicated
constraints, module dependency ownership and suitable use of JDK/existing utilities.
Input limits may belong to application; justify ownership rather than assuming every
constraint is a domain invariant. Apply the quality gate; tests passing does not close
architectural review. Do not
classify a valid JDK null/blank guard as a defect simply because a library could shorten it.

Return scope inspected, concrete file/symbol findings, scenario/impact, blocking versus
advisory classification, justified alternatives, and verdict with unverified scope.
Re-review corrections to material findings. Do not approve your own implementation;
coordinate with reviewer rather than replacing behavior/security/test review.
A summary-only or inaccessible-source review remains partial and cannot close delivery.

Write technical rationale in English. Link meaningful decisions to the feature write-up
or ADR; add interview learning only when transferable. Follow temporary cleanup rules.
