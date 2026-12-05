# Design

## Context

Homebrew 6 loads casks from non-official taps only when the user trusts them (`brew trust`), either the whole tap or a single item, and installing a fully qualified name (`user/tap/cask`) trusts that item. The project's `README.md` already added a whole-tap trust step; the installation guide, the update notice and the migration did not.

## Decisions

### Recommend the fully qualified install

`brew install --cask CiroFeliu/taxilane/taxilane` is one command, taps the repository by itself and trusts only the `taxilane` cask, which is what Homebrew recommends over trusting a whole tap. Alternative considered: keep `brew tap` + `brew trust --tap` + `brew install --cask taxilane`. Rejected: three steps, and it trusts every future item of the tap.

### Trust the new cask, not the old one, when moving from ShogunAi

Homebrew's own hint names the installed cask (`cirofeliu/taxilane/shogunai`), but that cask no longer exists in the tap. Trusting `cirofeliu/taxilane/taxilane` is what made `brew upgrade --cask shogunai` follow `cask_renames.json` on the test machine, and it also covers later upgrades. `brew update` goes first so a tap that still has the old contents gets the rename before the upgrade. The tap is written in lowercase, as Homebrew prints it.

### The packaged smoke test keeps trusting its local tap

The smoke test must read the cask (`brew info`, `brew --cache`) before installing it to put the built `.dmg` in Homebrew's cache, and both refuse an untrusted cask, so it can't install by fully qualified name without trusting first. It keeps its conditional `brew trust --tap`; the fully qualified install is covered by the check on a real machine described in the proposal.

### Old taps are renamed by `brew update`

Homebrew keys trust by the local tap name. A user who tapped `LuxionServer/shogunai` or `CiroFeliu/shogunai` gets the tap renamed to `cirofeliu/taxilane` by `brew update`, which follows GitHub's redirect of the renamed repository (`Tap#apply_redirected_remote!`, Homebrew 6.0.2 and later, which also carries the tap's trust over). On the test machine the tap was cloned from `LuxionServer/homebrew-shogunai` and `brew update` moved it to `cirofeliu/taxilane`. `brew update` updates Homebrew itself first, so only a Homebrew pinned to 6.0.0 or 6.0.1 would keep the old name; the guide gives those users a fallback that doesn't depend on the tap's name: uninstall `shogunai` and install by the full name.

### The plain Homebrew update command stays as it is

`brew upgrade --cask taxilane` needs the cask to be trusted, and every way of getting it already trusts it: the fully qualified install, the documented whole-tap trust of the 1.0.0 README, or the move from ShogunAi with its trust step. Taxilane didn't exist before Homebrew required trust, so there is no older untrusted `taxilane` installation.

### The 1.0.0 notes in the repository match the published release

The docs changelog is built from `.github/release-notes/`, so the 1.0.0 files take the published text, which is the release branch's, with the corrected Homebrew sentence, as on GitHub.

## Risks / Trade-offs

- [The empty `Caskroom/shogunai` folder] → After the upgrade Homebrew leaves an empty `shogunai` folder in its Caskroom, so `brew list --cask` lists it. Taxilane detects the `taxilane` cask first, so it reports no leftover. The guide doesn't mention it; `rmdir` removes it.
