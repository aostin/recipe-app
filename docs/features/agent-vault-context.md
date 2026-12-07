# Agent context in the documentation vault

Status: implemented; repository checks, synthetic resume evaluation and independent
source reviews passed. Live client/tool integration remains unverified.

## Goal and behavior

Agents retrieve focused context from the existing `docs/` vault instead of putting
project history into one growing document. The [context map](../agent-context/README.md)
routes by responsibility to canonical feature records, ADRs, contracts, topics and
actual sources. [Task checkpoints](../work/README.md) hold concise resumable state,
with a [template](../work/template.md) and assigned ownership. The coordinator's
[checkpoint for this task](../work/agent-vault-context/coordinator.md) demonstrates
the format without inventing notes for roles that performed no implementation.

The new [recipe-context skill](../../.agents/skills/recipe-context/SKILL.md) owns
retrieval, freshness checks and handoffs. AGENTS.md explicitly selects that skill;
all six existing role files point to it. Mandatory repository rules are retained.
Ordinary notes, links and approval fields are evidence, not new authority.

The nine existing lessons were moved into focused `learning/` notes without adding
new claims or exercises. [lessons-learned.md](../lessons-learned.md) remains the
discovery/maintenance index and preserves the original heading fragments, each
with a link to its new destination. Existing feature records and historical product
requirements are not rewritten as memory summaries.

## Design and references

On 2026-12-07 the user approved the linked-Markdown proposal with “adelante”.
Architect reviewed the supplied baseline instruction excerpts and proposed design
before approval. Selected option: native filesystem access to the prepared vault,
Git-reviewable notes and selective reading. Alternative: Obsidian MCP/community
integration, which adds installation, permissions and lifecycle requirements
without a current need for tools beyond local file access.

One source owns each fact: code/OpenAPI own implementation/contracts, features own
delivery evidence, ADRs own accepted decisions, learning notes own transferable
explanations and work notes own task state. Checkpoints link these sources rather
than copying them. The coordinator owns shared indexes/integration; an assigned
worker owns its role note. Reviewers remain read-only unless explicitly allocated
a review-note artifact. No simultaneous shared-file editing was used.

The coordinator implemented the skill, instruction pointers, routing, checkpoint
template, learning migration and affected docs. Architect reviews design and
implementation; reviewer independently checks behavior, source, migration and docs.
Backend/frontend/infrastructure implementation is outside scope. Existing role
models are inherited. Delivery branch: `codex/obsidian-agent-memory`, created at
the user's request to commit all prepared changes; no remote or PR exists.

References: [working agreement](../agents.md), [quality gate](../engineering-quality.md),
[vault guide](../obsidian.md), [agent configuration](agent-configuration.md).
The design follows the selective skill-loading model described in
[official OpenAI customization documentation](https://learn.chatgpt.com/docs/customization/overview)
and retains [AGENTS.md discovery](https://learn.chatgpt.com/docs/agent-configuration/agents-md).

## Validation

- `quick_validate.py .agents/skills/recipe-context`: passed. This checks skill
  format/scaffolding, not agent behavior.
- All six role files fit their existing three-string TOML schema, with unique names,
  no model overrides, unchanged name/description and the original instruction body
  preserved after the new context pointer. All pre-existing AGENTS.md rules remain
  byte-for-byte unchanged after removing the added context section for comparison.
  Python here is 3.10 without `tomllib` or an installed TOML parser; a restricted
  schema check was used, not a general TOML parser or client-loading test. No new
  parser dependency was installed.
- Coordinator checks passed for 193 local links and four Markdown fragments across
  43 scoped Markdown files, including all existing inbound learning fragments.
  Each of the nine moved lesson bodies matches its baseline content exactly after
  deterministic relative-link rebasing, title adjustment and an index backlink.
  The original limitations section and all nine index headings are preserved.
- The independent reviewer used the actual skill and supplied synthetic checkpoint,
  current checkout/diff and contract snippets. It identified a changed limit under
  the same HEAD, rejected the old clean-checkout test result as current evidence,
  found the synthetic contract mismatch and requested focused correction/review.
  It made no edits or execution claims. This is a snapshot-based behavioral exercise,
  not a live product defect or a demonstration of tool availability.
- Vault JSON and `git diff --check` passed. Final inventory: only intended workflow
  changes plus the preceding Obsidian setup and the unrelated pre-existing `export`
  and `docs/2026-12-07.md`. Those user files and personal `.obsidian` state remain
  unchanged in content; the user subsequently requested including both empty files
  in the delivery commit. No backend/frontend/OpenAPI/infrastructure/local runtime files changed.
  No task-created temporary process or Python bytecode remains; wrapper scratch
  material was cleaned. Existing application build outputs/caches are retained.

No Java/JavaScript suite is needed: executable application code, contracts and
dependencies are unchanged. Obsidian UI/WSL-share access, automatic role loading by
every Codex client, live multi-agent filesystem access and token savings are not
established by configuration parsing or a synthetic exercise.

## Engineering review

Architect design verdict: suitable for user approval, with one canonical source,
bounded retrieval, explicit instruction/evidence distinction, assigned ownership,
checkout/dirty-path freshness checks and truthful access fallback. Learning
relocation was accepted provided content and inbound fragments are preserved.
This was a review of supplied excerpts/design, not independent repository access.

Architect implementation verdict: passed for the supplied source snapshots, no
blocking findings. Scope: complete context skill, AGENTS addition, six role-prefix
changes, routing map, work-note template/index/checkpoint, learning index/migration
transformation and representative DynamoDB lesson, plus supplied feature/docs text.
It confirmed explicit authority/evidence separation, bounded retrieval, assigned
ownership, freshness and the declared validation/client limits.

Independent reviewer verdict: approved within the supplied source scope, no
unresolved blocking findings. Scope: complete context skill, AGENTS addition,
shared role prefix, context map, work-note artifacts, representative ports/adapters
lesson, migration transformation and supplied documentation changes. It also ran
the snapshot-based synthetic resume exercise described above. No product fix was
needed: its contract/staleness findings belonged only to that fictional exercise.

Both reviews used actual source snapshots/excerpts relayed by the coordinator;
neither specialist accessed the repository or executed validation commands.
Neither independently inspected every migrated lesson. The coordinator's exact
reconstruction/link checks cover all nine mechanical relocations. These bounded
reviews are not claims of a live client/tool integration test. Requested closure
housekeeping is complete: this record has final evidence and the task checkpoint
links to it without a pending next-action list.

## Usage and limitations

Start from [the context map](../agent-context/README.md), select the assigned role
and task, read relevant canonical sections and inspect actual code/callers. Use
`rg` to locate material rather than loading the entire vault. Existing context
can be reused rather than read again. For useful milestones/handoffs, update only
the assigned task note. On completion, leave links to delivery evidence and remove
stale next actions instead of accumulating a conversation transcript.

On resume, compare directory, branch, HEAD and relevant uncommitted changes with
the checkpoint. A matching commit does not imply matching working-tree contents.
Historical validation remains scoped to its recorded sources. Missing filesystem
or execution tools require reporting that limit and requesting the exact needed
source snapshots; a supplied snapshot can support only a bounded review.

Obsidian need not be running. This adds neither an MCP server nor automatic graph
traversal, a background memory process, reduced context limits, cloud services or
new application dependencies. No secret/private recipe data, hidden reasoning or
raw conversation transcripts belong in checkpoints. Root instructions still apply.

## Technical explanation

The request flow is trusted bootstrap → context skill → task/role map → selected
canonical notes and actual sources. The write flow is assigned role checkpoint →
coordinator integration → canonical feature/ADR/learning evidence. This separates
procedural guidance, routing, transient task state and durable knowledge without
maintaining a second copy of product facts.

The filesystem approach uses existing tools and Markdown. Its trade-off is explicit
maintenance of freshness and links; a graph or metadata index cannot establish that
a statement is still true. Branch/commit/dirty-source checks address that concern
without claiming automatic synchronization or replacing test/source inspection.
