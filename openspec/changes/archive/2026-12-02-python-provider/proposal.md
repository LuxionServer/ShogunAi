# Proposal

## Why

A fresh worktree of a Python repository doesn't run: it has no virtual environment, so every test, script and dev server fails until someone recreates `.venv` by hand. The roadmap's "Web stacks" section names Python virtual environments per worktree as the next step after Node.

## What Changes

- New opt-in `python` provider, declared as `"providers": { "python": {} }` in `.shogunai.json`.
- The tool is found from the files in the repository's main folder: uv (`uv.lock`), Poetry (`poetry.lock`) or pip (`requirements.txt`), in that order when there are several.
- Every new or provisioned worktree without `.venv` gets its own virtual environment in `.venv`, created and filled with the tool without rewriting its lockfile: `uv sync --locked`, `poetry install --no-interaction` with the environment kept in the project, or `python3 -m venv .venv` followed by `.venv/bin/python -m pip install -r requirements.txt`.
- The environment is never cloned from the base: a virtual environment holds absolute paths into the folder that made it (the editable install of the project, the scripts' shebangs, `activate`), so a clone would import the base's code.
- Installing runs the build backends of the project and of source packages, so it needs the repository's approval, like Node: the approval dialogs, `shogun trust` and its JSON say Python dependencies will be installed, and declaring the provider makes a repository need an approval.
- `shogun new`, `shogun provision` and the worktree creation hook report the outcome as a text line and as `python.environment` in JSON.
- Stack detection finds Python from the main folder's `pyproject.toml` or `requirements.txt`, and `shogun stacks` and the app suggest `python`.
- `shogun doctor` checks the tool the repository uses (`uv`, or `poetry` and `python3`, or `python3`) for projects that declare the provider.
- A `SessionStart` rule tells agents to sync the environment with the repository's tool after its dependency files change, never to link or copy `.venv` from another worktree, and to reserve dev server ports through `env`.
- The desktop app's "Repository configuration" offers a Python switch, and worktrees created from the app get the same preparation.
- The providers guide (English and Spanish) gets a Python section, and the roadmap gets a Python line under Platforms and the follow-ups this change leaves out.

## Capabilities

### New Capabilities

- `python-provider`: the opt-in Python provider: tool detection, creating a worktree's virtual environment, reporting the outcome, its tools in `shogun doctor` (installation check) and the agent context.

### Modified Capabilities

- `stack-detection`: detect the Python stack and suggest `python`.
- `repository-provisioning`: read and write `providers.python` in `.shogunai.json`.
- `repository-trust`: the approval of a repository that declares `python` covers installing its dependencies, and shows it.
- `project-configuration`: a switch for the Python provider in "Repository configuration".

## Impact

- `core`: new model and use case for the Python environment, `RepositoryProviders.python`, stack detection, approval subject and its digest, the worktree creation and provisioning flows, provider tool checks and the workflow rules.
- `cli`: `shogun new`, `shogun provision`, `shogun hook worktree-create`, `shogun stacks`, `shogun trust` and `shogun doctor` output.
- `desktopApp`: the Python switch, approval line and strings (English and Spanish). Worktrees created from the app get the preparation through the shared engine.
- Docs: `docs/guide/providers.md` and `.es.md`, `docs/roadmap.md` and `.es.md`.
- No new dependencies. Commands run as argv: `uv`, `poetry`, `python3` (`python` on Windows).
