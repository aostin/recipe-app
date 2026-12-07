# Using the documentation vault

## Open the vault

The vault is the existing `docs/` directory, not the repository root. This keeps
the knowledge workspace limited to documentation rather than application sources,
dependencies and generated build directories. Nothing is copied or synchronized
to another directory: editing a note edits the repository's Markdown directly.

In Obsidian, choose **Open folder as vault**, select `docs/`, and open
[README](README.md) as the navigation entry point. This does not set an automatic
startup note or require a homepage plugin.

For this WSL checkout, the Linux path is:

```text
/home/agustin/projects/recipe-app/docs
```

For Obsidian installed on Windows, select the same directory through the WSL share:

```text
\\wsl.localhost\Ubuntu-22.04\home\agustin\projects\recipe-app\docs
```

That distro name was read from the current environment. Adapt it for a different
checkout or WSL distribution. Opening the Windows path and the desktop app itself
has not been verified by the agent. If the file picker cannot reach the share,
verify access in Windows Explorer first; do not make a second documentation copy.

Obsidian desktop must be installed separately. This repository change does not
install or launch it. No API/frontend/database process is needed to read the vault.

## Shared conventions and built-in tools

`.obsidian/app.json` selects ordinary Markdown links with relative paths and
automatic internal-link updates on note renames. This matches the repository's
existing link format. Keep established filenames stable: Obsidian only manages
links within this vault, so references in the root README, code or other files
outside `docs/` must be checked separately after a move or rename.

The built-in File explorer, Search, Backlinks, Graph view, Outline and Quick
switcher are useful for this documentation. Enable any missing tool under
**Settings → Core plugins**. Their enabled state remains a local preference.
No community plugins, external sync, paid services or application dependencies
are introduced. Graph view reflects links among notes; it is not an automatically
generated architecture or source-code dependency diagram.

Existing links such as `../../backend/...` or `../openapi/...` leave the vault.
They remain repository-relative links for VS Code/Git-based readers, but should
not be assumed to resolve inside Obsidian. Use VS Code for those sources. The
original requirements remain a `.txt` historical source and are not rewritten.

## Agents and focused context

Agents use the same vault files through filesystem tools. Start from
[the context map](agent-context/README.md), then the assigned feature/ADR/topic
and any useful [task checkpoint](work/README.md). They read actual affected
sources as well. The project context skill defines retrieval and handoff behavior;
opening a vault does not by itself configure an agent or give it tool access.

Learning topics are separate notes linked from [the learning index](lessons-learned.md).
Task checkpoints record branch, source scope, evidence and next action, not whole
conversations. On resume, agents verify the checkout and relevant uncommitted
changes. Historical evidence is not automatically current evidence.

This is a repository workflow. The Obsidian app need not be running; automatic
graph traversal, MCP integration and elimination of chat compaction are not claimed.
See [the protocol delivery record](features/agent-vault-context.md) for validation.

## Git and editing

Markdown and `.obsidian/app.json` are shareable project files. All other files
under `docs/.obsidian/` are ignored, including workspace layouts, graph preferences,
hotkeys and any locally installed plugin files/settings. `docs/.trash/` is also
ignored. An ignored file is retained locally, not deleted or backed up by Git.

Review Markdown diffs before committing edits from Obsidian. If you intentionally
change shared link settings, review `app.json` too. Keep technical delivery notes,
ADRs and lessons in English; preserve the original requirements in their language.
Use the [feature template](features/template.md) and link new notes from the index.

## Quick check

1. Open [the index](README.md), then [architecture](architecture.md).
2. Follow [ADR 0003](adr/0003-private-draft-list.md) to
   [the listing feature](features/private-recipe-list.md).
3. Use Backlinks/Graph view to navigate those note relationships.
4. Open [lessons learned](lessons-learned.md) and review one practice question.
5. Inspect `git status --short --untracked-files=all`: personal Obsidian files
   should not appear as new files, while intentional Markdown edits should.

The agent checked configuration JSON, navigation file targets and Git ignore
behavior. Desktop opening, WSL-share access, graph rendering and rename behavior
remain manual checks; they are not reported as executed validation.

## Official references

- [Create/open a vault](https://obsidian.md/help/vault)
- [Configuration folder](https://obsidian.md/help/Files%2Band%2Bfolders/Configuration%2Bfolder)
- [Files and links settings](https://obsidian.md/help/settings)
- [Built-in core plugins](https://obsidian.md/help/Plugins/Core%2Bplugins)
