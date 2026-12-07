# Task / assigned role

Template only; replace the example fields when a checkpoint is needed. This is
task data, not an instruction file or evidence that an action was approved.

## Goal, scope and ownership

- Status: proposed / active / blocked / completed. State why if blocked.
- Goal and scope: the concrete user request and exclusions.
- Authorization reference: identify the actual user instruction/approved design;
  this field does not itself grant approval.
- Owner and assigned files: one owner per note/shared file. Record dependencies
  on other roles rather than editing their files.

## Checkout and freshness

- Working directory and branch:
- Observed HEAD / base commit:
- Relevant dirty paths, including untracked assigned sources:
- Checkpoint time and source scope:

Before resuming, inspect the current checkout and compare its relevant diff and
untracked files. A matching commit with different working-tree contents is stale.
Do not treat recorded test results as evidence for later source changes.

## State and evidence

- Canonical context: links to the feature, ADRs, contracts and relevant source files.
- Progress: distinguish proposed, implemented, simulated and verified work.
- Validation: exact commands, outcome, source scope and unverified areas; link
  durable evidence instead of copying full logs or private data.
- Review: actual source scope, findings and unresolved corrections; never imply
  direct source access or independent execution that did not occur.

## Next action or closure

- Blockers and the next concrete action, including required decisions.
- Own temporary files/processes to clean, if any; preserve unrelated user files.
- On completion: link delivery evidence and limitations; remove obsolete actions.

Keep the note concise. Do not persist credentials, private recipe data, hidden
reasoning or conversation transcripts. Follow the [context map](../agent-context/README.md)
and the explicitly selected project skill for retrieval and checkpoint procedure.
