# Agent vault context / coordinator

## Goal, scope and ownership

- Status: completed.
- Goal: let agents retrieve focused context from the existing documentation vault
  and resume through task notes rather than a global context document.
- Authorization: the user approved the linked-Markdown design on 2026-12-07
  with “adelante”, following the two-option proposal and architect design review.
- Owner: coordinator; instruction pointers, new context skill/map/checkpoint
  template, content-preserving learning split and affected docs. Architect and
  reviewer inspect read-only; no specialist-owned edit files were allocated.
- Exclusions: application changes, MCP/plugins, cloud services and model changes.

## Checkout and freshness

- Working directory: `/home/agustin/projects/recipe-app`.
- Delivery branch: `codex/obsidian-agent-memory`.
- Base HEAD observed: `e884543eb118ae2a1a9039fa582a7704fd4cf9f9`.
- Checkpoint date: 2026-12-07; instruction/documentation delivery. Use the delivery
  branch history to identify the resulting commit.
- Delivery includes the preceding Obsidian setup. This task adds
  AGENTS/role pointers, the context skill/map, work notes, learning topic files and
  related documentation. Inspect `git status` and the relevant diffs before resuming;
  the base commit alone does not capture this implementation.
- Pre-existing empty `export` and `docs/2026-12-07.md` retain their contents and
  are included under the user's later request to commit everything. Personal
  `.obsidian` files remain outside assigned ownership and Git tracking.

## State and evidence

- Design: [feature record](../../features/agent-vault-context.md).
- Retrieval routes: [context map](../../agent-context/README.md).
- Canonical learning: [learning index](../../lessons-learned.md).
- Implementation, repository checks, synthetic resume evaluation and bounded
  architect/reviewer source reviews are complete. Their scope and limitations are
  recorded in the feature write-up. Live client/tool or desktop integration is
  not established by this checkpoint.

## Closure

Delivery evidence is maintained in [the feature record](../../features/agent-vault-context.md).
No implementation action remains within this task. The user authorized committing
all prepared changes on a new branch on 2026-12-07. The delivery branch is recorded
above; additional integrations remain outside scope. No task-created temporary
process or unused scratch artifact remains.
