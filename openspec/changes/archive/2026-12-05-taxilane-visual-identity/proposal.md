# Proposal

## Why

The rename from ShogunAi to Taxilane (archived change `2026-12-05-rename-to-taxilane`) only changed names: the app still shows a samurai helmet with an "S" shield as its icon and in the menu bar, and its brand color is the red that came with it. Taxilane needs its own mark before 1.0.0 ships under the new name.

## What Changes

- New mark, chosen by the owner: a taxiway with branches that curve off to parking stands, which also reads as a branch with its worktrees. It is drawn in taxiway signage yellow on asphalt.
- The app icon becomes the new mark in every place it appears: the macOS `.icns`, the Windows `.ico`, the Linux `.png`, the window and dock icon, and the About window. The helmet artwork is removed.
- The menu bar icon on macOS stays a monochrome template (white on a dark menu bar, black on a light one), now drawn with the new mark. On Windows and Linux the tray icon is the colored mark.
- The brand color token changes from the brand red to taxiway yellow, in both schemes. It keeps its rule: it only appears in brand marks (logo, tray icon, About), never on a control, a link, a focus indicator or a state. Since warnings are also yellow-amber, the brand yellow must stay distinct from the warning colors, as the brand red stayed distinct from danger.
- The mark is defined once in code and the packaging icons are generated from it by a Gradle task, so the app icon, the tray icon and the docs logo cannot drift apart.
- The documentation gets the mark as its logo and favicon (`mkdocs.yml`), and the mark is exported as an SVG and PNG in `docs/assets/` for the website to reuse.
- The README screenshot (`docs/assets/control-tower.png`) shows no icon, but its title bar still says "ShogunAi". Retaking it needs the sample projects with agents waiting and working that the owner set up for it, so it is left to the owner and noted in the handoff.
- Legacy names kept on purpose by the rename's transition (the `shogun` command, `SHOGUN_*` variables, `.shogunai*` files) are not touched.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `app-icon`: the app's icon is Taxilane's mark, the same in the installers, the window, the dock and the About window.
- `tray-menu`: the menu bar or tray icon is Taxilane's mark, a monochrome template on macOS and colored elsewhere.
- `visual-theme`: the brand color is taxiway yellow instead of red, and it stays distinct from the warning colors.
- `ui-consistency`: the focus indicator rule names the brand yellow instead of the brand red.

## Impact

- `desktopApp`: `ui/tray/TrayIcons.kt` and its test, a new shared mark drawing in the UI layer, the brand tokens in `ui/theme/Color.kt` and `TaxilaneColors.kt` with `ColorSchemeTest`, the icon resources (`desktopApp/icons/icon.{png,icns,ico}`, `src/main/resources/icons/icon.png`) and a Gradle task in `desktopApp/build.gradle.kts` that regenerates them.
- Docs: `mkdocs.yml` (logo, favicon), `docs/assets/` (mark SVG and PNGs), `docs/architecture/ui.md` and its Spanish translation (brand color).
- The website (`taxilane.dev`, another repository and session) is building its own favicon and a yellow-on-asphalt theme; it can reuse the exported mark. That overlap is noted for the owner, not handled here.
- No change in behavior beyond what is drawn; no migration.
