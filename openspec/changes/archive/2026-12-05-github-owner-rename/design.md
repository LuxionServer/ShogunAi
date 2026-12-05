# Design

## Context

The repository and its four companions now belong to `CiroFeliu`. The remote, the Actions secrets (`HOMEBREW_TAP_TOKEN`, `SCOOP_BUCKET_TOKEN`, `WINGET_TOKEN`) and the winget submission already use the new owner; only the text in this repository still names `LuxionServer`.

## Decisions

### Replace the owner, not the redirects

Every reference names `CiroFeliu` directly instead of relying on GitHub's redirects, which stop working if the old name is ever taken again.

### Historical text keeps the old name

Archived OpenSpec changes and published release notes record what was true when they were written. They are left as they are, so after this change `git grep -i luxionserver` only finds those.

### The winget identifier changes without a migration

The package was never accepted as `LuxionServer.ShogunAi`, so no machine has it installed under that identifier. `DetectInstallChannelUseCase` looks only for `CiroFeliu.ShogunAi`, with no fallback for the old one.

### Installed Herdr plugins keep working

Herdr records the owner a plugin was installed from, but ShogunAi's plugin health never compares it: only the plugin id, its state and its source kind matter. A plugin installed from `LuxionServer/ShogunAi` stays healthy, and a reinstall uses the new source. The fixture copied from `herdr plugin list --json` is updated to the new owner, since that is what a new install records.

### The `.msi` manufacturer is `CiroFeliu`

Chosen by the maintainer, matching the GitHub owner and the winget publisher prefix. Windows Installer matches upgrades by the upgrade code, which stays the same, so a newer `.msi` still replaces one built with the old manufacturer.

## Risks

- A link this change misses keeps working through the redirect, so it would go unnoticed. `git grep -i luxionserver` outside the historical files is the check.
