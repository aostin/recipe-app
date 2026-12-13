# Recipe App documentation

This folder is the project's Obsidian vault and its canonical documentation.
Open `docs/` as an existing vault, then open this note. Start with the
[Obsidian setup guide](obsidian.md) for paths, Git conventions and limitations.
These are ordinary Markdown files; VS Code and Git use the same files.

## Product and current behavior

- [Domain and invariants](domain.md)
- [Implemented API](api.md)
- [Delivery plan and next proposals](plan.md)
- [Original requirements v1.3](requirements-source-v1.3.txt) — historical source;
  open the text file in VS Code if your Obsidian setup does not display it.

## Architecture and decisions

- [Architecture](architecture.md)
- [ADR 0001: local baseline](adr/0001-base-local.md)
- [ADR 0002: local private drafts](adr/0002-private-draft-local.md)
- [ADR 0003: private draft listing](adr/0003-private-draft-list.md)
- [ADR 0004: atomic editing and confirmation](adr/0004-recipe-edit-confirm.md)
- [AI security proposal](ai-security.md) — proposed controls, not implemented AI.

## Feature records

- [Agent configuration](features/agent-configuration.md)
- [Create and read private drafts](features/private-recipe-draft.md)
- [Responsive private-draft UI](features/private-recipe-ui.md)
- [Mis recetas: private draft list](features/private-recipe-list.md)
- [Edit and confirm private recipes](features/recipe-edit-confirm.md)
- [Obsidian vault setup and validation](features/obsidian-vault.md)
- [Agent vault context protocol and validation](features/agent-vault-context.md)
- [Feature write-up template](features/template.md)

Each record owns its implementation status, evidence and limitations. Add links
here when introducing notes; preserve the existing paths used by code reviews.

## Learning and collaboration

- [Agent context map](agent-context/README.md)
- [Task checkpoints](work/README.md)
- [Lessons learned and interview exercises](lessons-learned.md)
- [Working with agents](agents.md)
- [Engineering quality gate](engineering-quality.md)

Start a learning session with a lesson, follow its implementation/ADR evidence,
then answer the practice question. Keep proposed exercises distinct from delivered
capabilities. Avoid copying feature or architecture content into a parallel notebook.

Code and the OpenAPI file live outside this vault. Use VS Code to follow those
repository-relative references; see the setup guide before moving or renaming notes.
