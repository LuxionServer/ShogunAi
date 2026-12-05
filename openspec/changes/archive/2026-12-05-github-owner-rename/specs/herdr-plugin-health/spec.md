## MODIFIED Requirements

### Requirement: Reinstall the Herdr plugin from the command line
`shogun hooks install --herdr` SHALL, when the plugin is broken or missing, list the Herdr commands it will run, ask before running them unless `--yes` is given, and reinstall the plugin from the repository. When the plugin is installed or disabled it SHALL say so and run nothing.

#### Scenario: Reinstall a broken linked plugin
- **WHEN** the plugin is linked to a deleted folder and the user runs `shogun hooks install --herdr --yes`
- **THEN** ShogunAi runs `herdr plugin unlink shogunai.worktrees` and then `herdr plugin install CiroFeliu/ShogunAi/integrations/herdr --yes`, and afterwards the plugin is installed

#### Scenario: Reinstall a broken GitHub install
- **WHEN** the plugin was installed from GitHub and Herdr reports a warning for it
- **THEN** the first command is `herdr plugin uninstall shogunai.worktrees` instead of `unlink`

#### Scenario: Install a missing plugin
- **WHEN** the plugin is missing and the user confirms
- **THEN** only `herdr plugin install CiroFeliu/ShogunAi/integrations/herdr --yes` runs

#### Scenario: Not confirmed
- **WHEN** the user answers anything but yes
- **THEN** no Herdr command runs and the output says nothing was changed

#### Scenario: Already installed or disabled
- **WHEN** the plugin is installed, or disabled by the user
- **THEN** the command says so, runs no Herdr command and exits with code 0

#### Scenario: A Herdr command fails
- **WHEN** a reinstall command fails, e.g. because there is no network
- **THEN** the command prints Herdr's error on standard error, runs no further command and exits with code 1

#### Scenario: Herdr not installed
- **WHEN** the `herdr` command can't be found
- **THEN** the command says Herdr isn't installed and exits with code 1

#### Scenario: Options that don't apply
- **WHEN** `--herdr` is given with `--project`, or with an action other than `install`
- **THEN** the command fails with a usage error
