# python-provider Specification

## Purpose

Defines the Python provider: an opt-in provider that gives every new or provisioned worktree of a Python repository its own virtual environment, created with the repository's tool once the repository is approved, and tells agents how to keep it current.

## Requirements

### Requirement: Opt-in Python provider
Everything the Python provider does SHALL apply only to repositories whose `.taxilane.json` declares `"providers": { "python": { … } }`. For any other repository the system SHALL NOT create a virtual environment, run a Python tool, report anything about Python environments, nor add Python rules to the agent context.

#### Scenario: Repository without the provider
- **WHEN** a repository with `pyproject.toml` and `uv.lock` doesn't declare the provider and a worktree is created
- **THEN** no virtual environment is created, no Python tool runs and the result says nothing about a Python environment

### Requirement: Find the Python tool from the main folder
The tool SHALL be found from the files in the repository's main folder: `uv.lock` for uv, `poetry.lock` for Poetry, `requirements.txt` for pip. When several are present, the first of uv, Poetry and pip SHALL win. Files in subfolders SHALL be ignored.

#### Scenario: uv repository
- **WHEN** the main folder has `pyproject.toml` and `uv.lock`
- **THEN** the tool is uv

#### Scenario: Poetry lock next to an exported requirements file
- **WHEN** the main folder has `poetry.lock` and `requirements.txt`
- **THEN** the tool is Poetry

#### Scenario: Requirements file only
- **WHEN** the main folder has `requirements.txt` and no lockfile
- **THEN** the tool is pip

#### Scenario: Nothing to install from
- **WHEN** the main folder has `pyproject.toml` and none of `uv.lock`, `poetry.lock` and `requirements.txt`
- **THEN** no tool is found, nothing is created or installed, and the result says the environment is needed because there is no lockfile nor requirements file

### Requirement: Prepare the environment when a worktree is prepared
For a repository that declares the provider, creating a worktree in every creation flow and provisioning an existing worktree SHALL prepare its virtual environment in `.venv` in the worktree's main folder when that folder has no `.venv`. It SHALL run after the files are copied, the pods are prepared and the Node dependencies are prepared, and before the post-creation commands. A worktree that already has `.venv` SHALL be left unchanged.

#### Scenario: Post-creation command after the environment
- **WHEN** the repository also declares `uv run python manage.py migrate` as an approved post-creation command
- **THEN** it runs after the environment is created

#### Scenario: Already present
- **WHEN** an existing worktree that has `.venv` is provisioned
- **THEN** nothing is created or installed and the result says the environment is present

### Requirement: Never clone the environment from the base
The system SHALL create each worktree's environment with the repository's tool and SHALL NOT clone, copy nor link a virtual environment from the base repository or another worktree, because a virtual environment holds absolute paths into the folder that created it.

#### Scenario: Base has an environment
- **WHEN** the base repository has an up-to-date `.venv` and a worktree is created
- **THEN** the worktree's `.venv` is created by the tool in the worktree, and none of its files point into the base repository

### Requirement: Install with the tool and its lock
The system SHALL create the environment in the worktree's main folder without rewriting its lockfile: `uv sync --locked` for uv; `poetry install --no-interaction` with `POETRY_VIRTUALENVS_IN_PROJECT=true` for Poetry; `python3 -m venv .venv` and then `.venv/bin/python -m pip install -r requirements.txt` for pip. On Windows pip SHALL use `python` and `.venv\Scripts\python.exe`.

#### Scenario: uv repository
- **WHEN** an approved repository with `uv.lock` creates a worktree
- **THEN** `uv sync --locked` runs in the worktree and the result reports the environment as created with uv

#### Scenario: Poetry keeps the environment in the worktree
- **WHEN** an approved repository with `poetry.lock` creates a worktree
- **THEN** `poetry install --no-interaction` runs in the worktree with `POETRY_VIRTUALENVS_IN_PROJECT=true`

#### Scenario: pip repository
- **WHEN** an approved repository with only `requirements.txt` creates a worktree on macOS
- **THEN** `python3 -m venv .venv` runs, then `.venv/bin/python -m pip install -r requirements.txt`, both in the worktree

### Requirement: Install only when the repository is approved
The system SHALL create the environment only when the repository is approved; otherwise it SHALL run nothing and report the environment as needed because the repository isn't approved, naming the commands to run.

#### Scenario: Repository not approved
- **WHEN** the repository isn't approved and the worktree is created by `taxilane hook worktree-create`
- **THEN** no Python tool runs, and the result says the environment is needed because the repository isn't approved and names the commands

### Requirement: The environment is ignored by Git
After creating the environment, the system SHALL make sure `.venv` holds a `.gitignore` that ignores everything in it, writing one when the tool didn't, so the environment never shows as untracked files of the worktree.

#### Scenario: Python without its own gitignore
- **WHEN** `python3 -m venv` creates `.venv` without a `.gitignore`
- **THEN** `.venv/.gitignore` is written with `*` and `git status` of the worktree shows no `.venv` files

### Requirement: The environment never fails the worktree
When a command can't be found, exits with an error or fails in any other way, the worktree SHALL be kept, the `.venv` this preparation created SHALL be removed so a later provision retries, and the result SHALL report the environment as needed with the reason: the command wasn't found, or its exit code and the last lines of its error output. Each command SHALL stop after 30 minutes and be cancellable like a post-creation command.

#### Scenario: Tool not installed
- **WHEN** the repository uses uv, `uv` can't be found and a worktree is created
- **THEN** the worktree is created and the result says the environment is needed because `uv` wasn't found

#### Scenario: Install fails
- **WHEN** `uv sync --locked` exits with code 1 because `pyproject.toml` and `uv.lock` are out of sync
- **THEN** the worktree is created, the post-creation commands still run, the worktree has no `.venv`, and the result says the environment is needed with the exit code and the error lines

#### Scenario: pip install fails after the environment was created
- **WHEN** `python3 -m venv .venv` succeeds and the pip install exits with an error
- **THEN** `.venv` is removed and the result says the environment is needed

#### Scenario: Cancelled
- **WHEN** the user cancels the creation while `poetry install` runs
- **THEN** the command is stopped like a post-creation command

### Requirement: Environment in the command results
`taxilane new`, `taxilane provision` and the worktree creation hook SHALL report the outcome when the provider is declared: in text as one line, and in JSON as `python.environment` with `status` `created`, `present` or `needed`, the `tool` when one was found, and, when needed, the `reason` and the commands.

#### Scenario: JSON output
- **WHEN** `taxilane provision --json` runs in a worktree without `.venv` of an approved uv repository and `uv sync --locked` succeeds
- **THEN** the JSON has `python.environment.status` `created` and `tool` `uv`

#### Scenario: Needed in text
- **WHEN** `taxilane new TASK-123` creates a worktree of an unapproved repository with `poetry.lock`
- **THEN** the output has a line saying the Python environment is needed, why, and the command to run, such as `poetry install --no-interaction`

#### Scenario: Provider not declared
- **WHEN** the repository doesn't declare the provider
- **THEN** the JSON has no `python` field and the text has no line about it

### Requirement: Tell the agent how to keep the environment current
The `SessionStart` context and `taxilane guide resources` for a repository that declares the provider SHALL say that the worktree has its own `.venv`, to sync it with the repository's tool after the dependency files change, naming the tool and its files, never to link or copy `.venv` from another worktree, and to take dev server ports from variables declared with `${port}`.

#### Scenario: uv repository
- **WHEN** a session starts in a worktree of a repository that declares `python` and has `uv.lock`
- **THEN** the context says to run `uv sync` after `pyproject.toml` or `uv.lock` change

#### Scenario: Guide
- **WHEN** the user runs `taxilane guide resources` in a worktree of a repository that declares the provider
- **THEN** the output includes the same Python rule

### Requirement: Python tools in the installation check
For each registered project whose repository declares `python`, the installation check SHALL report a check for each tool it needs: `uv` for a uv repository, `poetry` and the Python interpreter for a Poetry repository, and the Python interpreter for a pip repository or one with nothing to install from. A missing tool SHALL be a warning with the fix to install it.

#### Scenario: uv project
- **WHEN** a project declares `python`, has `uv.lock`, and `uv` is on the `PATH`
- **THEN** `taxilane doctor` reports one passing check for `uv`, naming where it was found

#### Scenario: Poetry missing
- **WHEN** a project declares `python`, has `poetry.lock` and `poetry` isn't found
- **THEN** a Python check is reported and the Poetry check warns, with the fix to install Poetry
