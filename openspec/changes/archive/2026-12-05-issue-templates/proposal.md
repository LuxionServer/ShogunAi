# Proposal

## Why

`CiroFeliu/ShogunAi` is public and has issues enabled, but it has no issue templates, no contribution notes, and the docs never say how to report a problem. A report arrives as a blank issue, without the version, the system or the `shogun doctor` output needed to act on it, and nothing warns the reporter that whatever they paste is published: real paths, private repository names, employers or secrets.

Issues are meant to be the one channel for reports, including the ones the maintainer finds while using ShogunAi at work, which are filed like any other user's.

## What Changes

- A bug report form in `.github/ISSUE_TEMPLATE/bug_report.yml` asks for the version, the operating system, whether it happens in the desktop app or in the `shogun` command, the steps to reproduce it, what was expected and what happened, and the output of `shogun doctor`. It opens with a visible notice that the repository is public and that reports use generic placeholders instead of real paths, private repository names, company names or secrets.
- A feature request form in `.github/ISSUE_TEMPLATE/feature_request.yml` asks for the problem, the proposed change and its acceptance criteria, with the same notice.
- `.github/ISSUE_TEMPLATE/config.yml` disables blank issues and links to the user guide.
- The README, in both languages, gains a short section on reporting a problem or suggesting a change that points to the new issue forms.

## Capabilities

### New Capabilities

- `issue-reporting`: how users report problems and suggest changes through the repository's issue forms.

### Modified Capabilities

None.

## Impact

- `.github/ISSUE_TEMPLATE/`: three new files.
- `README.md` and `README.es.md`: one new section each.
- No code, test or workflow changes.
