# Tasks

## 1. Commands

- [x] 1.1 Change `UpdateCommands.LEGACY_HOMEBREW` to `brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai`, updating first the tests that expect it in `core` and `cli` and seeing them fail; verify with `./gradlew test koverVerify`

## 2. Docs

- [x] 2.1 Use `brew install --cask CiroFeliu/taxilane/taxilane` in `docs/guide/installation.md` and `.es.md` and both READMEs, removing the `brew tap` and whole-tap `brew trust` steps, and give the trust step for moving from ShogunAi in the guide; verify with `mkdocs build --strict` and `git grep` that no instruction says `brew tap CiroFeliu/taxilane` or the old moving command

## 3. Release notes

- [x] 3.1 Bring `.github/release-notes/1.0.0.md` and `.es.md` in line with the published release, with the corrected Homebrew sentence

## Follow-up

- Cut `release/1.0.1` with these fixes, with its notes and title.
