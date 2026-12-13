# Task checkpoints

Keep resumable state in `work/<task>/<assigned-role>.md` only when it is useful.
Start from [the template](template.md); the coordinator assigns note ownership
and maintains this index. Workers update only their assigned note. Reviewers
remain read-only unless a review-note artifact is explicitly assigned.

| Task | Checkpoint | Delivery evidence |
| --- | --- | --- |
| Agent vault context | [Coordinator](agent-vault-context/coordinator.md) | [Feature record](../features/agent-vault-context.md) |
| Recipe editing and confirmation | [Coordinator](recipe-edit-confirm/coordinator.md) | [Feature record](../features/recipe-edit-confirm.md) |
| Recipe editing PR feedback | [Coordinator](recipe-edit-confirm/pr-review.md) | [Feature record](../features/recipe-edit-confirm.md) |

The checkpoint carries its own current status. At completion, link the feature
record and leave no stale next-action list. Keep accepted decisions in ADRs and
transferable learning in focused notes, not in an accumulating task transcript.
The [context map](../agent-context/README.md) provides routes to canonical sources.
