# Design

## Context

See proposal.md for why. Today:

- `desktopApp/icons/icon.{png,icns,ico}` and `desktopApp/src/main/resources/icons/icon.png` are raster artwork of the samurai helmet, with no source file in the repository. The resource is read by `rememberAppIconPainter` (window icon, About) and `setDockIcon` in `main.kt`; the packaging DSL and the notifications helper's bundle use the `.icns`, `.ico` and `.png`.
- `ui/tray/TrayIcons.kt` draws a simplified helmet with Java2D on a unit square: a 44 px white or black template on macOS, and a 64 px slate-and-red version elsewhere, also used by the Windows notification balloon. `TrayIconsTest` checks sizes, colors and the crest cut out of the template.
- The theme's `brand` token (`BrandRedLightScheme`, `BrandRedDarkScheme`, plus an unused `BrandRed`) is defined but drawn nowhere today; `ColorSchemeTest` checks that no role uses it.
- No tool on the owner's Mac renders SVG (`rsvg-convert`, ImageMagick, Inkscape and Pillow are absent); `sips` and `iconutil` are there.
- The website (`taxilane.dev`) plans a theme of asphalt grays with signage yellow in dark mode and a darker amber in light mode, but has no colors written yet.

## Goals / Non-Goals

**Goals:**

- One definition of the mark's geometry, used by the tray icon at runtime and by every exported asset.
- Packaging icons that can be regenerated with one command after a change to the mark.
- A palette that matches what the website is going to use.

**Non-Goals:**

- Changing the UI's accent (slate blue), primary (ink) or status colors. The owner chose to adopt the new color for the brand token; nothing in the UI's controls uses the brand, so no screen changes color.
- The website's favicon, header logo and theme (other repository and session).
- A wordmark or typeface for "Taxilane": the About window keeps the theme's `titleLarge`.
- Retaking the README screenshot (`docs/assets/control-tower.png`): it shows no icon, and its "ShogunAi" title bar is a leftover of the rename that needs the owner's sample projects with live agents to retake.

## Decisions

### The mark: one trunk, two branches, two stands

On a unit square: a vertical centerline (the trunk) slightly left of center, from near the top to near the bottom, and two branches that leave it at different heights and curve up and to the right into a filled circle each (the stands), like the owner's chosen sketch. Lines have round caps and a stroke of about 8% of the side, so they stay at least one pixel wide at 16 px; the stands are about 12% across. Exact coordinates are tuned while implementing by rendering at 16, 32 and 1024 px and looking at them; the spec only fixes what must stay legible.

Alternatives considered: edge lights (blue dots along the taxiway, as real taxiways have) and a dashed hold line across the trunk. Both disappear below 32 px and add a second accent color; left out.

### Colors

- `BrandYellow` `#F5C518` (hue ≈ 47°): the mark on asphalt, and the brand token in the dark scheme.
- `BrandYellowLightScheme` `#A37800` (hue ≈ 44°): the brand token in the light scheme, for a mark drawn directly on a light surface.
- Asphalt: the existing `Neutral11` `#1B1E24`, so the tile matches the app's dark surfaces.

The warning colors are amber (`WarningDark` `#EDB352`, hue ≈ 37°; `WarningLight` `#9A5200`, hue ≈ 32°), so the brand is a purer, greener yellow than any of them. A new test in `ColorSchemeTest` asserts the brand's hue is at least 5° from every warning color in both schemes (the closest pair today is 7.7°), replacing the red-specific test, and the existing "no role uses the brand" test checks the yellow values. `BrandRed`, `BrandRedLightScheme` and `BrandRedDarkScheme` are removed.

The website (`taxilane.dev`) agreed to the same values: `#F5C518` and `#A37800` (graphics only, never text) as its brand colors and asphalt `#1B1E24` behind its logo and favicon, with the app's neutral scale mapped onto its gray steps. For text and links it uses accents of its own that keep WCAG AA (`#F5C518` in dark mode, `#856100` in light mode); the app needs no equivalent, because its brand never colors text or controls.

### Geometry in the UI layer, drawn by Java2D

A new `ui/brand/TaxilaneMark.kt` exposes the mark as Java2D shapes on the unit square (`markShapes()`) and a renderer `drawMark(size, style)` with three styles: `Template(color)` (the mark alone on transparency), `Tile` (asphalt rounded square with a small margin, mark in yellow; for tray and Windows/Linux icons) and `MacTile` (the same tile inset to Apple's icon grid, 824 of 1024, with its corner radius). `TrayIcons.kt` keeps its public functions (`trayIconImage`, `rememberTrayIconPainter`) and calls `drawMark`; `drawHelmet` and its shapes go away.

Alternative considered: an SVG master file checked in and rasterized by a tool. Rejected: there is no SVG renderer on the machine or in the JDK, adding one (a Gradle plugin or a Batik dependency) costs more than the mark is worth, and the tray needs Java2D shapes anyway.

### Exported assets generated from test code by a Gradle task

The exporter lives in the desktop app's test source set (`dev.taxilane.ui.brand.BrandAssetExport`), so it is never shipped and adds nothing to the app's coverage figures. It writes:

- `desktopApp/icons/icon.png` and `desktopApp/src/main/resources/icons/icon.png` (512 px, `Tile`),
- `desktopApp/src/main/resources/icons/dock.png` (1024 px, `MacTile`), which `setDockIcon` uses so the running app's Dock icon keeps Apple's grid like the `.icns` instead of the full-bleed tile,
- `desktopApp/icons/icon.ico` (PNG-compressed entries at 16, 24, 32, 48, 64, 128 and 256 px, `Tile`), with a small ICO writer of its own (header, directory, PNG payloads),
- an `.iconset` folder (`MacTile`, 16 to 1024 px with `@2x`), turned into `desktopApp/icons/icon.icns` by `iconutil`,
- `docs/assets/logo.svg` (`Tile`, paths converted from the shapes' `PathIterator`, strokes outlined with `createStrokedShape`) and `docs/assets/logo.png` (256 px) and `docs/assets/favicon.png` (64 px).

A Gradle task `:desktopApp:exportBrandAssets` (a `JavaExec` on the test runtime classpath, followed by `iconutil` as argv on macOS only, like the notifier's `codesign` step) runs it. The ICO and SVG writers have unit tests in the same source set; they run with `./gradlew test`. The generated files are committed: packaging must not depend on running the exporter.

Alternative considered: generating the icons at build time in `packageDmg`/`packageMsi`. Rejected: `iconutil` exists only on macOS, while the `.msi` and `.deb` are built on Windows and Linux runners.

### Tests on the committed resource

A desktop test reads `/icons/icon.png` from the classpath and asserts that it is the new mark: the asphalt at a tile point, the brand yellow on the trunk, and transparency outside the tile. It does not compare pixels exactly, so a JDK's antialiasing differences don't break it, but it fails if the old artwork is restored or the export was forgotten.

### Docs

`mkdocs.yml` gets `theme.logo: assets/logo.svg` and `theme.favicon: assets/favicon.png`. `docs/architecture/ui.md` and `ui.es.md` say "brand yellow" and describe the brand rule against warning instead of danger, and mention where the mark is defined and how to regenerate its assets.

## Risks / Trade-offs

- [The mark looks fine at 1024 px but muddy at 16 px] → render every size during implementation and check the 16 and 32 px images by eye before committing; the stroke width is chosen for 16 px first.
- [The exporter drifts from the committed files] → the classpath resource test catches a forgotten export of the main icon; the task is documented next to the brand in `docs/architecture/ui.md`.
- [The website picks other yellows] → the hex values are handed to the owner in the handoff; aligning the website is that session's work.

## Migration Plan

None: icons and colors change with the next release. Users who pinned the old app icon in the Dock or taskbar get the new one when they update.
