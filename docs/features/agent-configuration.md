# Agent configuration and engineering review

Status: configured and validated locally; source-snapshot review and synthetic
behavioral evaluation completed within the scope recorded below.

## Goal and behavior

Six specialists: architect, backend, frontend, infrastructure, reviewer and ai_security.
The coordinator owns integration and communication. The user approved adding architect
and stronger maintainability controls on 19 October 2026. Agents inherit the session
model. Role files describe behavior; the coordinator must dispatch the required work.

Architect independently reviews significant designs before user approval and checks
implementation conformance before delivery. Reviewer retains correctness, security,
test and documentation review. Material findings require corrections and evidence;
summary-only review is partial and cannot close the delivery gate. Small corrections
can omit a separate design pass with a recorded reason.

## Design and references

- [Working agreement](../agents.md) and [repository rules](../../AGENTS.md).
- [Engineering quality gate](../engineering-quality.md).
- [Architect role](../../.codex/agents/architect.toml) and
  [architecture skill](../../.agents/skills/recipe-architecture/SKILL.md).
- [Official subagent configuration](https://learn.chatgpt.com/docs/agent-configuration/subagents).

The feature template now requires concrete engineering review evidence. Backend and
reviewer instructions link the same gate. Named rules and ownership matter; a role
label or passing tests alone does not establish design quality.

## Utility decision

No executable Java or dependency change is needed. The application module currently
declares domain plus test-scoped JUnit, and domain has no external dependency.
`actor == null || actor.isBlank()` is accepted Java 21. Apache Commons Lang provides
`StringUtils.isBlank(actor)`, but adding a library only to shorten this guard is not
justified here. Reassess when an approved direct dependency has broader value; do not
borrow framework/SDK internal utilities or assume transitive dependencies are stable.

## Validation

- Parsed all six standalone agent TOML files, checked required string fields, unique
  names and absence of model/effort overrides.
- Ran quick_validate.py on all five project skills; all passed. Revalidated the
  architecture skill after the evaluation-driven clarification.
- Checked local Markdown file targets in the affected documents and searched for
  obsolete role-count and no-architect statements; none remained in those sources.
- Java tests were not repeated: executable Java and POMs are unchanged in this task.

## Engineering review

The user directly authorized this focused role/process change. No separate product
or runtime architecture design pass was needed because deployment, application behavior
and dependencies remain unchanged.

Architect evaluated the complete supplied architecture skill, its ownership clarification,
and the complete architect role source. A synthetic createFromText example contained
an unnamed input limit, positional initial revisions and valid JDK blank guards. The
agent identified the unnamed values, retained the JDK guards, and refused to approve
application readiness without the missing domain/repository/caller sources. The first
run incorrectly assumed the input limit belonged to the domain. The skill and quality
gate were clarified to require justified ownership; re-review corrected that assumption.
This was an instruction evaluation, not a review of the live application's architecture.

Reviewer inspected the complete supplied architect TOML and quality-gate Markdown,
plus the exact changed rule sections in AGENTS.md/docs/agents.md, backend/reviewer
TOMLs and skills, and the feature-template review section. No blocking findings were
reported in that scope. Reviewer did not inspect the architecture skill or ancillary
README/plan/lessons documents; architect inspected the skill, and the coordinator
checked those ancillary edits and links. Both agents reviewed literal source snapshots
or excerpts supplied in messages rather than reading files directly. Neither agent
independently ran configuration validation. The evidence does not certify unrelated
application code or prove that future reviews will catch every issue.

The coordinator retained own scratch material only within scripts/with-temp.sh,
whose exit trap removed it, and inspected git status including untracked sources.

## Usage and limitations

The approved 2026-12-07 [vault-context follow-up](agent-vault-context.md) adds
selective retrieval and task-checkpoint pointers to all six roles. Its own feature
record owns migration, behavioral evaluation and review evidence; the configuration
validation above describes the earlier role/gate delivery.

The coordinator applies the gate when dispatching work within an approved task. This
is a procedural agent requirement, not enforced by CI or a promise that errors cannot
escape. Real source inspection and truthful review limits are mandatory for delivery.
No AWS action, merge or new dependency is authorized by the architect role.

Temporary runs use scripts/with-temp.sh; only their own scratch directory is removed.
Existing unrelated files and useful build artifacts are preserved. GitHub is not yet
connected, so there is no PR link or verified remote workflow.
