# Tasks

## 1. Commands

- [ ] 1.1 Change `UpdateCommands.LEGACY_HOMEBREW` to `brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai`, updating first the tests that expect it in `core`, `cli` and `desktopApp` and seeing them fail; verify with `./gradlew test koverVerify`

## 2. Docs

- [ ] 2.1 Use `brew install --cask CiroFeliu/taxilane/taxilane` in `docs/guide/installation.md` and `.es.md` and both READMEs, removing the `brew tap` and whole-tap `brew trust` steps, and give the trust step for moving from ShogunAi in the guide; verify with `mkdocs build --strict` and `git grep` that no instruction says `brew tap CiroFeliu/taxilane` or the old moving command

## 3. Release

- [ ] 3.1 Write the 1.0.1 notes in both languages and its release title
