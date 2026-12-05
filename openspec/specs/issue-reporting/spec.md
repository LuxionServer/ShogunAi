# issue-reporting Specification

## Purpose

Lets users report problems and suggest changes through the repository's issue forms, with what is needed to act on them and without publishing private details.

## Requirements

### Requirement: New issues start from a form
The repository SHALL offer a bug report form and a feature request form when someone opens a new issue, SHALL NOT allow blank issues, and SHALL link to the user guide from the issue chooser.

#### Scenario: Opening a new issue
- **WHEN** someone opens a new issue in the repository
- **THEN** they choose between the bug report form, the feature request form and a link to the user guide, with no option for a blank issue

### Requirement: Bug reports collect what is needed to reproduce them
The bug report form SHALL require the Taxilane version, the operating system, whether the problem happens in the desktop app, the `taxilane` command or both, the steps to reproduce it, what was expected and what happened, and SHALL offer an optional field for the output of `taxilane doctor`.

#### Scenario: Submitting a bug report without the steps
- **WHEN** someone submits the bug report form with the steps to reproduce left empty
- **THEN** GitHub refuses to create the issue until the field is filled

#### Scenario: Pasting the output of taxilane doctor
- **WHEN** someone pastes the output of `taxilane doctor` into its field
- **THEN** the issue shows it as a code block that keeps its alignment

### Requirement: Feature requests state the problem and how to accept the change
The feature request form SHALL require the problem, the proposed change and its acceptance criteria.

#### Scenario: Submitting a feature request
- **WHEN** someone submits the feature request form
- **THEN** the issue has a section for the problem, the proposed change and the acceptance criteria

### Requirement: Forms warn that reports are public
Every issue form SHALL start with a notice that the repository is public and that reports must not include real paths, private repository names, company names or secrets, suggesting generic placeholders instead, and SHALL require the reporter to confirm they checked for them.

#### Scenario: Opening any issue form
- **WHEN** someone opens the bug report or the feature request form
- **THEN** the notice is the first thing in the form, and the form cannot be submitted until the confirmation is checked

### Requirement: The README explains how to report a problem
The README, in English and Spanish, SHALL say how to report a problem or suggest a change, pointing to the repository's issue forms.

#### Scenario: Reading the README
- **WHEN** someone reads the README on GitHub
- **THEN** it has a section that links to the new issue page and names the bug report and feature request forms
