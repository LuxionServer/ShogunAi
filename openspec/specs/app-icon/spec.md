# app-icon Specification

## Purpose
Gives the desktop app its own icon, both in the window and in the native installers.

## Requirements

### Requirement: Icono de ventana
La aplicación de escritorio SHALL mostrar un icono propio (no el icono por defecto de Java/AWT) en la barra de título y en el dock/taskbar mientras la ventana principal está abierta.

#### Scenario: Ventana con icono personalizado
- **WHEN** se lanza la app y se crea la ventana principal
- **THEN** la ventana usa el icono propio de la app como `windowIcon`, en vez del icono por defecto de Compose/Java

### Requirement: Icono en el paquete nativo
El artefacto empaquetado de cada plataforma (Dmg en macOS, Msi en Windows, Deb en Linux) SHALL incluir el icono propio de la app en el formato nativo que espera esa plataforma.

#### Scenario: Instalación en macOS
- **WHEN** se genera el paquete `.dmg` y se instala la app
- **THEN** el icono que aparece en Finder/Dock es el `.icns` propio de la app, no el icono genérico de Compose

#### Scenario: Instalación en Windows
- **WHEN** se genera el paquete `.msi` y se instala la app
- **THEN** el ejecutable y el acceso directo muestran el `.ico` propio de la app

#### Scenario: Instalación en Linux
- **WHEN** se genera el paquete `.deb` y se instala la app
- **THEN** el icono mostrado en el lanzador de aplicaciones es el `.png` propio de la app

### Requirement: Taxilane mark as the app icon
The app's icon SHALL be Taxilane's mark: a taxiway centerline with branches that curve off to parking stands, in taxiway yellow on an asphalt tile. The same mark SHALL be used in the native packages, the window, the dock or taskbar and the About window, and no ShogunAi artwork (helmet, "S" shield) SHALL remain in any of them.

#### Scenario: Installed app
- **WHEN** the app is installed from its `.dmg`, `.msi` or `.deb`
- **THEN** Finder, the Dock, the Start menu or the launcher show Taxilane's mark

#### Scenario: About window
- **WHEN** the user opens About Taxilane
- **THEN** the icon shown above the name is Taxilane's mark

#### Scenario: Small sizes stay legible
- **WHEN** the icon is shown at 16 or 32 pixels
- **THEN** the centerline and at least one branch with its stand are still distinguishable
