# Design

## Context

What a Python repository looks like to ShogunAi, and what a fresh worktree lacks. See proposal.md for why.

- **Layout.** A `pyproject.toml` at the root, locked by uv (`uv.lock`) or Poetry (`poetry.lock`), or a plain `requirements.txt` installed with pip. Poetry repositories often export a `requirements.txt` next to their lock. PDM (`pdm.lock`), Pipenv (`Pipfile.lock`), Hatch and conda (`environment.yml`) exist but are less common.
- **Ignored and generated.** The environment lives in `.venv` at the root for uv (its default) and is created there by `python3 -m venv .venv`. Poetry keeps it in its cache folder unless `virtualenvs.in-project` is set or `.venv` already exists in the project. uv writes `.venv/.gitignore`; `python -m venv` only does since Python 3.13.
- **A fresh worktree doesn't run.** `uv run`, `poetry run`, `pytest` or `manage.py` fail or build an environment on the fly with nobody's approval.
- **A virtual environment isn't relocatable.** Checked on a uv environment while planning: `bin/activate` hard-codes `VIRTUAL_ENV='<base>/.venv'`, the console scripts' shebangs name `<base>/.venv/bin/python`, and the project's editable install is a `.pth` file holding `<base>/src`. `bin/python` links to the interpreter, which is fine. A clone of the base's `.venv` would make the worktree import the base's code.
- **Installing runs code.** uv, Poetry and pip build the project itself (an editable install through its build backend, which can be a `setup.py` in the repository) and any source distribution with its build backend.
- **Machine.** Python 3.15, uv 0.5 and pip are installed where this was planned; Poetry isn't.

## Goals / Non-Goals

**Goals:**

- A fresh worktree of a Python repository runs its tests and scripts with no manual step.
- Never run repository code the user hasn't approved.
- uv, Poetry and pip from the first version.

**Non-Goals:**

- Cloning the environment from the base. See the first decision.
- PDM, Pipenv, Hatch, conda. They keep declaring their install as a post-creation command. Roadmap follow-up.
- Python projects in subfolders (a `backend/` next to a `web/`). Same follow-up as Node's.
- Installing Python or switching versions (`.python-version`, pyenv). uv installs the interpreter it needs by itself; for Poetry and pip a missing or wrong version shows as a failed install.
- Showing or cleaning the tools' caches (uv's and pip's caches, Poetry's cache). Joins Node's follow-up on package manager caches.
- Showing the outcome in the desktop app after creating a worktree. Node's isn't shown either; the CLI, the hook and their JSON report it.

## Decisions

**Recreate, never clone.** Unlike `node_modules` and pods, a virtual environment holds absolute paths into the folder that made it (Context). Rewriting them (`activate`, every script's shebang, `.pth` files, `direct_url.json` of editable installs) depends on each tool's layout and still misses packages that record paths at install time; uv's `--relocatable` covers scripts but not the editable `.pth`. So each worktree gets its environment from the tool, which is also quick where it matters: uv fills the environment from its global cache with copy-on-write on macOS, so a second worktree syncs in seconds, and Poetry and pip reuse their download caches. Cloning stays a roadmap follow-up only if measurements show a need. Alternatives: clone and rewrite paths, rejected as fragile and silently wrong when it misses one; symlink the base's `.venv`, rejected because worktrees exist to diverge.

**Installing needs the repository's approval.** The same choice Ciro made for Node: the approval subject gains `pythonInstall`, true when the repository declares the provider, so a repository with only the provider declared needs an approval, the dialogs and `shogun trust` show a line saying Python dependencies will be installed, and a pull that adds the provider invalidates an earlier approval. The digest adds `"pythonInstall": true` to the canonical form only when it is true, so every existing approval stays valid. It runs inside the environment preparation, right after Node's, with `WorktreeEnvironment.declarationApproved`. When it isn't approved, the result says the environment is needed and names the commands. Alternative: installing only third-party wheels without approval, rejected: the project's own editable install is the repository's code, and skipping it leaves an environment where the project doesn't import.

**Tool from the main folder, in a fixed order.** `uv.lock`, then `poetry.lock`, then `requirements.txt`. A lock wins over `requirements.txt` because Poetry and uv users export one for other tools, and uv before Poetry because a repository migrating to uv keeps the old lock for a while more often than the reverse. There is no field like `packageManager` to read. A `pyproject.toml` with none of these files is reported as needed, without running `uv lock`, `poetry lock` or `pip install .`, which would write a lockfile or install unpinned versions.

**Commands that don't rewrite the lock.** `uv sync --locked` fails instead of updating `uv.lock`. `poetry install --no-interaction` doesn't rewrite `poetry.lock` and fails when it no longer matches `pyproject.toml`; it runs with `POETRY_VIRTUALENVS_IN_PROJECT=true` (environment variables win over Poetry's config files) so the environment lands in the worktree's `.venv` instead of Poetry's cache, where it would be shared by path hash and invisible to the `present` check. pip runs in two steps, `python3 -m venv .venv` and `.venv/bin/python -m pip install -r requirements.txt`, so packages go into the new environment and never into the user's Python. On Windows the interpreter is `python` and the environment's `.venv\Scripts\python.exe`; the use case takes the operating system as a parameter so both paths are tested on the macOS job. The engine gets it from a new `EnginePorts.hostOs`, which `hostEnginePorts` fills from the host environment. Each command has the 30-minute install limit and is cancellable.

**`.venv` is ignored and never left half made.** After a successful install, `.venv/.gitignore` is written with `*` when the tool didn't write one, so the worktree's `git status` stays clean and cleanup doesn't see untracked files. When any step fails, the `.venv` this preparation created is removed, because a later provision would otherwise report a broken environment as `present`. A `.venv` that existed before is never touched.

**Already present.** A worktree that has `.venv` in its main folder is left as is, also when provisioned again, and reported as `present`. Syncing after the branch changes its dependencies is the agent's job, which the session rule tells it.

**One step after Node.** A `PythonEnvironmentPreparer` port with a `PreparePythonEnvironmentUseCase`, called by `PrepareWorktreeEnvironmentUseCase` after Node with the approval passed in. The outcome is `PreparedWorktree.python`, then `Worktree.python` and `ProvisionResult.python`, a `PythonEnvironment` sealed model: `Created(tool)`, `Present`, `Needed(project?, reason)` with reasons `NothingToInstall`, `NotApproved`, `NotFound(executable)`, `Exited(code, lines)`, `Unexpected(message)`. Failures never roll the worktree back.

**Detection.** Python is detected when the main folder has `pyproject.toml` or `requirements.txt`; `uv.lock` and `poetry.lock` join the evidence. Only file names are read. A `requirements.txt` in `docs/` (like this repository's MkDocs one) doesn't count, since detection only looks at the main folder for this stack.

**`shogun doctor`.** `ProviderToolId` gets `PYTHON`, `UV` and `POETRY`. A uv repository checks only `uv`, which brings its own interpreter; Poetry checks the interpreter and `poetry`; pip and a repository with nothing to install from check the interpreter. The interpreter check looks for `python3`, or `python` on Windows. Fixes point to python.org, uv's and Poetry's installation pages.

**Agent context.** A workflow rule shown for repositories that declare `python`, with the tool filled in: the worktree has its own `.venv`; run `uv sync`, `poetry install` or `.venv/bin/python -m pip install -r requirements.txt` after the dependency files change; never link or copy `.venv` from another worktree, since it holds absolute paths; dev servers take their port from a variable declared with `${port}`.

**Desktop.** `SuggestedProvider.PYTHON` needs a label and a switch in "Repository configuration" (English and Spanish), `RepositoryConfigDraft` carries `python`, the creation dialog shows the Python install line; the desktop app gets the preparer through the shared `ShogunEngine` composition.

**Dispatch lines only in shared files.** Everything new lives in new files (`PythonEnvironment.kt`, `PreparePythonEnvironmentUseCase.kt`, the CLI's `PythonEnvironmentText.kt`). The files that list every provider get one Python line next to Node's: `ProviderDeclarations.kt`, `ProviderOptions.kt`, `RepositoryConfigFields.kt`, `StackDetection.kt`, `DetectRepositoryStacksUseCase.kt`, `CheckProviderToolsUseCase.kt`, `WorkflowRules.kt`, the approval subject and trust store. Four of the touched files sit at their length cap, so code moves out of them in this change and no cap is raised:
- `CommandJson.kt` (948): the Flutter JSON and text functions move to a new `FlutterPubGetText.kt`, next to `NodeDependenciesText.kt`.
- `ShogunCli.kt` (3358 of 3363): the pods, Flutter, Node and Python lines that `shogun new`, `shogun provision` and the hook print one by one become a single `preparationLines` function in a new `PreparationText.kt`.
- `WorktreeCreation.kt` (440): the local files check (`LocalFilesCheck`, `checkLocalFiles` and its helpers) moves to a new `LocalFilesCheck.kt`. The file drops below the default 400 lines, so its entry leaves `FILE_LENGTH_CAPS`.
- `ProjectConfigViewModel.kt` (823): `acceptSuggestion` becomes an extension function in a new `StackSuggestionActions.kt`.

**Coverage.** No new `@Serializable` class whose fields all have defaults is added, so `core`'s maximum of missed branches doesn't change.

## Risks / Trade-offs

- [Recreating is slower than cloning for Poetry and pip] → uv, the common choice for new projects, is fast from its cache; Poetry and pip reuse downloads. Cloning is a roadmap follow-up if it turns out to matter.
- [`UV_PROJECT_ENVIRONMENT` set in the user's shell sends uv's environment elsewhere] → ShogunAi doesn't override it, since the user chose it; the worktree then has no `.venv`, so every provision syncs again, which uv does quickly. The guide says so.
- [Poetry with `virtualenvs.create = false`] → Poetry installs into whatever interpreter runs it. The environment variable only sets in-project; such repositories should not declare the provider, which the guide says.
- [The desktop app started from Finder doesn't see the shell's `PATH`] → The executor already adds Homebrew's folders; uv's default `~/.local/bin` and pyenv shims aren't there, so the app reports them as not found while the CLI and the hook work. Same follow-up as Node's.
- [Poetry isn't installed on the planning machine] → Unit tests cover every tool's commands with a fake executor, and the end-to-end check runs uv and pip for real.

## Migration Plan

Nothing to migrate. Repositories that don't declare `python` behave as before and keep their approvals.
