## MODIFIED Requirements

### Requirement: Ship a Herdr plugin for worktrees created from Herdr
The repository SHALL ship a Herdr plugin manifest in `integrations/herdr/`, installable with `herdr plugin install CiroFeliu/ShogunAi/integrations/herdr`, that declares support for macOS, Linux and Windows and runs `shogun hook herdr` on Herdr's `worktree.created` and `worktree.removed` events, passing it as an argument list without a shell.

#### Scenario: Plugin installed
- **WHEN** the user installs the plugin and Herdr creates a worktree (from its UI, `herdr worktree create` or its socket API)
- **THEN** Herdr runs `shogun hook herdr` with the event in its environment

#### Scenario: Worktree removed from Herdr
- **WHEN** the plugin is installed and Herdr removes a worktree (from its UI, `herdr worktree remove` or its socket API)
- **THEN** Herdr runs `shogun hook herdr` with the `worktree.removed` event in its environment

#### Scenario: Manifest accepted by Herdr
- **WHEN** the manifest is linked with `herdr plugin link integrations/herdr`
- **THEN** Herdr links it without errors or warnings and lists its `worktree.created` and `worktree.removed` hooks
