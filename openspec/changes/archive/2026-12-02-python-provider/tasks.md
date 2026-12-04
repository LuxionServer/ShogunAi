# Tasks

## 1. Room in the capped files

- [x] 1.1 Move the Flutter JSON and text functions from `CommandJson.kt` to a new `FlutterPubGetText.kt`, the local files check from `WorktreeCreation.kt` to a new `LocalFilesCheck.kt`, the per-tool preparation lines that `ShogunCli.kt` prints in `shogun new`, `shogun provision` and the hook to a `preparationLines` function in a new `PreparationText.kt`, and `acceptSuggestion` from `ProjectConfigViewModel.kt` to an extension in a new `StackSuggestionActions.kt`, without changing behaviour or caps; verify with `./gradlew test` (architecture tests included)

## 2. Declaration, detection and approval

- [x] 2.1 Read and write `providers.python` in the `.shogunai.json` reader and writer (`RepositoryProviders.python`), keeping unknown options; verify with tests for the `repository-provisioning` delta scenarios
- [x] 2.2 Add `Stack.PYTHON` and `SuggestedProvider.PYTHON("python")`, detect it from the main folder's `pyproject.toml` or `requirements.txt` with `uv.lock` and `poetry.lock` as evidence, and list it in `shogun stacks` text and JSON; verify with detection tests for the Python repository, subfolder-only and suggestion scenarios and a CLI test
- [x] 2.3 Add `pythonInstall` to the approval subject (true when `python` is declared), counting in `isEmpty` and in the digest only when true, and show it in `shogun trust` text and JSON and the `shogun new`/`provision` question; verify with tests for the `repository-trust` delta scenarios, including that an existing approval without the provider keeps its digest

## 3. Python environment

- [x] 3.1 Add the `PythonEnvironment` model and the tool resolver (uv, Poetry, pip order; commands per tool and per operating system; Poetry's in-project variable); verify with unit tests for every tool, several files at once, nothing to install from, and Windows commands
- [x] 3.2 Add `PreparePythonEnvironmentUseCase`: skip when undeclared, `present` when `.venv` exists, `needed` when not approved or nothing to install from, otherwise run the tool's commands, write `.venv/.gitignore` when missing, and remove the `.venv` it created when a step fails; verify with fake-executor tests for each `python-provider` install, failure, not-found, timeout and cancellation scenario
- [x] 3.3 Call it from `PrepareWorktreeEnvironmentUseCase` after Node with the environment's approval, carry the outcome to `Worktree.python` and `ProvisionResult.python`, and wire it in `ShogunEngine`; verify with use case tests for the order before post-creation commands and the failure that keeps the worktree
- [x] 3.4 Report the outcome in `shogun new`, `shogun provision` and `shogun hook worktree-create` as a text line and as `python.environment` in JSON, absent when the provider isn't declared; verify with CLI tests for each output

## 4. Doctor and agent context

- [x] 4.1 Add `PYTHON`, `UV` and `POETRY` provider tool checks with their fixes (CLI report and desktop English and Spanish texts); verify with `CheckProviderToolsUseCase` and report text tests for the uv, Poetry, pip and Windows interpreter cases
- [x] 4.2 Add the Python workflow rule (condition: Python provider; tool and files filled in) for `SessionStart` and `shogun guide resources`; verify with workflow rule tests for the uv and guide scenarios

## 5. Desktop app

- [x] 5.1 Add the Python label, the suggestion's branch and the switch in "Repository configuration", carry `python` in `RepositoryConfigDraft`, and show the Python install line in the creation dialog's approval (English and Spanish); verify with view model tests for the `project-configuration` delta scenarios and the switch in `RepositoryConfigSectionUiTest`

## 6. Documentation

- [x] 6.1 Write the Python section of `docs/guide/providers.md` and `providers.es.md` (tools and files, why the environment is recreated, approval, `.venv` and its `.gitignore`, Poetry's in-project environment, `UV_PROJECT_ENVIRONMENT`, ports) and add Python to the detection table; verify `mkdocs build --strict` passes

## 7. Integration

- [x] 7.1 Run `./gradlew test koverVerify` and fix any coverage rule that fails
- [x] 7.2 In scratch uv and pip projects, declare `python`, approve them, and check with the built CLI that `shogun new` creates `.venv` without paths into the base, that the worktree's `git status` is clean, that it reports `needed` when unapproved, and that the project's tests run in the new worktree

## Workflow follow-up

- Update `docs/roadmap.md` and `docs/roadmap.es.md` when archiving: remove the "Python virtual environments" bullet of "Web stacks", add a Python line under Platforms in Direction, and add the follow-ups as new bullets (PDM, Pipenv, Hatch and conda; Python projects in subfolders; cloning environments if recreating proves slow).
- Archive with `/opsx:archive` before opening the pull request, with `--base develop` and `--assignee CiroFeliu`.
