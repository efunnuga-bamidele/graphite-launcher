# Changelog

All notable changes to Graphite Launcher. Versions follow [SemVer](https://semver.org).

## [1.2.0] - unreleased

### Added
- Home-screen widgets from other apps, stacked between the clock and the apps.
- A widget picker, and controls in settings to move a widget up or down, make it taller or
  shorter (1 to 6 rows) and remove it.

### Changed
- Pinned app rows give way to widgets: fewer rows are drawn when widgets need the room, and
  widgets never take more than 60% of the space.

## [1.1.0] - unreleased

### Added
- Icon size setting: Small (44dp), Medium (48dp) or Large (56dp), used on home, dock and drawer.
- Drag-and-drop reordering for pinned apps and dock apps. Long-press and move to reorder;
  long-press and let go still opens the app menu.
- Six apps per row as an option.

### Changed
- Icons default to Medium (48dp). They were 56dp.
- The clock is smaller (56sp, was 84sp), leaving more room for apps.
- The phone wallpaper shows by default, with a soft dark tint. Turn it off in settings for the
  plain dark background. A choice already saved in settings is kept.
- Up to six rows of pinned apps (was three). Only the rows that fit on screen are drawn.

## [1.0.0] - 2026-12-23

First test build: home screen, auto-categorised drawer, search, suggestions, pinned apps, dock,
app menu, settings and notification dots.
