# Tasks

## 1. Code and tests

- [x] 1.1 Change `HerdrPlugin.SHOGUN_PLUGIN_SOURCE`, `UpdateCommands.WINGET_ID`, `GitHubReleaseSource`'s endpoint and default release page, and the About window's repository URL to `CiroFeliu`
- [x] 1.2 Update the tests, end-to-end tests and the Herdr plugin list fixture that name the old owner
- [x] 1.3 Change the `.msi` vendor in `desktopApp/build.gradle.kts` to `CiroFeliu`, leaving `upgradeUuid` untouched

## 2. Release

- [x] 2.1 Point the Cask and Scoop templates in `.github/` at `CiroFeliu/ShogunAi`
- [x] 2.2 In `release.yml`, clone the tap and the bucket from `CiroFeliu` and publish winget updates for `CiroFeliu.ShogunAi`

## 3. Docs

- [x] 3.1 Update README (both languages), `mkdocs.yml`, `AGENTS.md` and `integrations/herdr/README.md`
- [x] 3.2 Update the guides, architecture pages, agents page and process pages in both languages, including the release guide's bucket, winget and token setup

## 4. Validation

- [x] 4.1 `git grep -i luxionserver` only finds archived OpenSpec changes and published release notes
- [x] 4.2 `./gradlew test koverVerify` and `./gradlew :cli:e2eTest` pass
