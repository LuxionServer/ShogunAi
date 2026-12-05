# Tasks

## 1. Brand color

- [ ] 1.1 Replace `BrandRed`, `BrandRedLightScheme` and `BrandRedDarkScheme` in `ui/theme/Color.kt` with `BrandYellow` (`#F5C518`) and `BrandYellowLightScheme` (`#A37800`), and point `LightTaxilaneColors.brand` and `DarkTaxilaneColors.brand` at them; verify `./gradlew :desktopApp:compileKotlin` has no warnings.
- [ ] 1.2 In `ColorSchemeTest`, check that no role uses a brand yellow value, add a test that the brand of each scheme differs from that scheme's warning, warning container and on-warning-container colors, and update the brand token assertion; write the warning test first and see it fail against a brand set to a warning color, then verify `./gradlew :desktopApp:test --tests '*ColorSchemeTest'` passes.

## 2. The mark and the tray icon

- [ ] 2.1 Add `ui/brand/TaxilaneMark.kt` with the mark's shapes on the unit square (trunk, two curved branches, two stands) and `drawMark(size, style)` with the `Template(color)`, `Tile` and `MacTile` styles; cover it with `TaxilaneMarkTest` (template only in its color on transparency, tile corners transparent, asphalt inside the tile, brand yellow on the trunk and on each stand, `MacTile` inset to 824/1024), and verify the test passes.
- [ ] 2.2 Rewrite `TrayIcons.kt` to draw the mark (44 px template on macOS, 64 px `Tile` elsewhere) and remove `drawHelmet` and its shapes; update `TrayIconsTest` to the new mark (white-only and black-only templates, colored icon with the brand yellow on the trunk and asphalt, follows the system), and verify it passes.
- [ ] 2.3 Render the mark at 16, 32, 64 and 1024 px into the scratchpad and check by eye that the trunk, the branches and the stands stay distinct at 16 and 32 px; tune the geometry until they do and re-run 2.1 and 2.2.

## 3. Exported assets

- [ ] 3.1 Add the ICO writer and the SVG writer to the desktop app's test source set (`dev.taxilane.ui.brand`), with unit tests: the ICO header, directory entries (size, offset, length) and PNG payloads read back with `ImageIO`; the SVG is well-formed XML with the tile and the mark as filled paths in the asphalt and brand colors. Verify they pass.
- [ ] 3.2 Add `BrandAssetExport` (test source set) writing the PNGs, the `.ico`, the `.iconset` and the SVG to the paths in design.md, and the `:desktopApp:exportBrandAssets` Gradle task (`JavaExec` on the test runtime classpath, then `iconutil -c icns` as argv on macOS only); verify the task runs and produces every file.
- [ ] 3.3 Run the task and replace the helmet assets: `desktopApp/icons/icon.png`, `icon.icns`, `icon.ico`, `desktopApp/src/main/resources/icons/icon.png`, and add `docs/assets/logo.svg`, `logo.png`, `favicon.png`; open each by eye (`sips`/Preview for the `.icns` and `.ico`) and verify no helmet remains.
- [ ] 3.4 Add a desktop test that reads `/icons/icon.png` from the classpath and checks asphalt inside the tile, brand yellow on the trunk and transparency outside; see it fail against the old helmet resource before 3.3's export, and verify it passes after.

## 4. Docs

- [ ] 4.1 Set `theme.logo: assets/logo.svg` and `theme.favicon: assets/favicon.png` in `mkdocs.yml`; verify `mkdocs build --strict` succeeds and the built site's header and tab show the mark.
- [ ] 4.2 Update `docs/architecture/ui.md` and `ui.es.md`: brand yellow instead of red, the rule against warning instead of danger in the theme and contrast paragraphs, and where the mark is defined and how `exportBrandAssets` regenerates its assets; verify both files say the same.

## 5. Integration

- [ ] 5.1 Search the repository (outside archived changes and the decisions log) for samurai or helmet remnants (`helmet`, `samurai`, `crest`, `BrandRed`) and verify none is left, while the transition's legacy names (`shogun` command, `SHOGUN_*`, `.shogunai*`) are untouched.
- [ ] 5.2 Run the desktop app (`./gradlew :desktopApp:run`, on the small secondary screen) and check the window/dock icon, the About window and the menu bar icon in light and dark menu bars.
- [ ] 5.3 Run `./gradlew test koverVerify` and verify every module passes; raise a desktop floor if a figure crosses a whole percentage.

## Workflow follow-up

- Run `code-review high` on the uncommitted change and fix what holds up.
- Archive the change (`/opsx:archive`), check the roadmap in both languages, then make the implementation commit and push.
- Open the pull request against `feature/rename-to-taxilane`, or against `develop` with its latest merged in if the rename has been merged by then, assigned to CiroFeliu.
- Hand the owner the palette (`#F5C518`, `#A37800`, asphalt `#1B1E24`) and the exported `docs/assets/logo.svg` for the website, and the README screenshot retake.
