## ADDED Requirements

### Requirement: Tray icon shows the Taxilane mark
The menu bar or tray icon SHALL draw Taxilane's mark. On macOS it SHALL be a monochrome template, white on a dark menu bar and black on a light one, following the system's appearance as it changes. On Windows and Linux it SHALL be the colored mark, taxiway yellow on asphalt.

#### Scenario: Dark menu bar on macOS
- **WHEN** the app runs on macOS with a dark menu bar
- **THEN** the icon is the mark drawn only in white on a transparent background

#### Scenario: Light menu bar on macOS
- **WHEN** the app runs on macOS with a light menu bar
- **THEN** the icon is the mark drawn only in black on a transparent background

#### Scenario: Windows or Linux tray
- **WHEN** the app runs on Windows or on a Linux desktop with a system tray
- **THEN** the icon is the colored mark, with its centerline in the brand yellow

#### Scenario: Notification balloon on Windows
- **WHEN** a notification is shown through the tray on Windows
- **THEN** it carries the same colored mark
