# Tasks

## 1. Issue forms

- [x] 1.1 Add `.github/ISSUE_TEMPLATE/bug_report.yml` with the public-repository notice and confirmation, version, operating system, surface, steps, expected and actual behaviour, and optional `shogun doctor` output
- [x] 1.2 Add `.github/ISSUE_TEMPLATE/feature_request.yml` with the same notice and confirmation, the problem, the proposed change and the acceptance criteria
- [x] 1.3 Add `.github/ISSUE_TEMPLATE/config.yml` disabling blank issues and linking to the user guide on `main`

## 2. Docs

- [x] 2.1 Add a "Reporting a problem" section to `README.md` and its translation to `README.es.md`

## 3. Validation

- [x] 3.1 The three YAML files parse and follow GitHub's issue form syntax
- [x] 3.2 `openspec validate issue-templates --strict` passes; `mkdocs build --strict` runs in the Docs workflow, since the change touches no page under `docs/`
