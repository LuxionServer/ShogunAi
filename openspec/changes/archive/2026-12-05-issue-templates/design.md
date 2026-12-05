# Design

## Context

The repository is public. Its docs live in `docs/` and are built with MkDocs in CI, but they are not published as a site: readers browse them on GitHub. The product is being renamed (the `rename-to-taxilane` change), which is planned but not yet on `develop`.

## Decisions

### Issue forms, not Markdown templates

GitHub's YAML issue forms make the fields that matter required (version, system, surface, steps, `shogun doctor` output) and render the public-repository notice as text the reporter can't delete, unlike a Markdown template whose guidance is just editable text in the body.

### The notice is a markdown block at the top of each form, plus a required checkbox

The notice says the repository is public and lists what never goes in a report: real paths, private repository names, company names, tokens or keys. It suggests the same placeholders the project uses in its own tests (`~/projects/main-repo`, `TASK-123`). A required checkbox confirms the report has been checked for them, so the notice isn't only scrolled past.

### Version and system are free text

The version comes from `shogun --version` or the desktop app's About window, and the system needs its version and architecture (`macOS 27 on Apple Silicon`), which a dropdown can't capture. The surface (desktop app, `shogun` command, both) is a dropdown, since its answers are fixed.

### `shogun doctor` output is optional and rendered as code

It is the single most useful attachment, but the reporter may not have the command installed (a desktop app report from the zip). The field uses `render: text` so the output keeps its alignment, and its description reminds the reporter that the output names their projects and paths, which must be replaced by placeholders.

### The contact link points to the user guide on `main`

There is no published docs site, so `config.yml` links to `docs/guide/` on GitHub. `main` only receives releases, so the guide there matches the released version a reporter is running, while `develop` may describe unreleased behaviour.

### The README carries the "how to report" section; no new docs page

A support or contributing page in `docs/` would hold two sentences. The README is what a visitor sees first on GitHub, and the issue chooser shows the forms and the guide link itself. If the project later grows contribution rules (pull requests from outside, a code of conduct), a `CONTRIBUTING.md` becomes worth it.

### Names as on `develop` today

The forms say ShogunAi and `shogun`, as `develop` does. The rename to Taxilane is still being planned in another branch; whichever change merges second updates these files.

## Risks

- GitHub only validates issue forms when they are used. The YAML is checked locally against the documented form syntax, and the forms are checked on the pushed branch's issue chooser preview before the pull request is opened.
