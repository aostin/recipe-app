# Obsidian documentation vault

Status: prepared; repository checks passed. Desktop validation pending.

## Goal and behavior

Use the existing `docs/` directory as an Obsidian vault without creating a second
documentation source. [The index](../README.md) connects product, architecture,
ADRs, features, learning and collaboration notes. [The guide](../obsidian.md)
explains opening the vault on Linux/Windows WSL and its limitations.

## Design and references

The user requested adding a documentation vault. Two placements were considered:
the repository root exposes root README/source references but includes dependency
and build directories; `docs/` keeps the vault focused and uses existing notes.
The latter was selected. Links to code/OpenAPI outside the vault remain for VS Code
and repository readers; their resolution inside Obsidian is not promised.

Only `.obsidian/app.json` is shared, with Markdown/relative link preferences.
Other Obsidian state and vault trash are Git-ignored. No community plugins,
sync/hosting, desktop installation, backend/frontend changes or new dependencies.

## Validation

Configuration JSON parsed successfully; all 28 local links in the new notes resolve
to existing files. `git check-ignore --no-index` verified five representative
personal-state/trash paths are ignored and the four new shareable files remain
versionable, without creating fixture files. `git diff --check` passed.
Backend/frontend tests are not
needed: executable application code and dependencies are unchanged. Obsidian UI,
Windows WSL-share opening, graph rendering and rename behavior are unverified.

## Engineering review

This is a small documentation/configuration change with no domain, persistence,
HTTP or deployment effect, so a separate architectural design pass is unnecessary.
The coordinator owns `.gitignore`, README, vault configuration, index, guide and
this record; the independent reviewer inspects the actual changes read-only,
sequentially after implementation using the `recipe-review` skill. The reviewer
approved the complete supplied `.gitignore` additions, JSON configuration, root
README section, documentation index, setup guide and this record, with no blocking
findings. This was an independent source-snapshot review, without filesystem access
or independently executed commands; repository-check evidence is coordinator-run.
The reviewer confirmed the canonical-file approach, shared/personal Git separation
and explicit outside-vault/desktop-validation limitations.

The initial setup inventory contained the six intended configuration/documentation
files and the pre-existing untracked `export` file, which remained untouched. No
temporary files or processes were created; existing app artifacts/caches retained.

The subsequent [agent-context adaptation](agent-vault-context.md) extends this vault
with role routing, focused learning notes and task checkpoints. Its feature record
owns the later validation and workspace inventory.

## Usage and limitations

Open `docs/` using **Open folder as vault**, then open `README.md`. Built-in Search,
Backlinks, Graph view and Outline can be enabled in core-plugin settings. Use the
guide for exact checkout paths and references. Obsidian edits the canonical files;
review changes in Git. Notes outside `docs/` are outside the vault's link management.
