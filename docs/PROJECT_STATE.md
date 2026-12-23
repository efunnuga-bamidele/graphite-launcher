# Project state

Last updated: 2026-12-23

| Phase | Done | Next | Blockers |
| --- | --- | --- | --- |
| 1.1.0 look and drag | Icon size, smaller clock, wallpaper default, six rows, drag-to-reorder (branch `feat/home-density-drag`) | Build on CI, test on the POCO X7, merge, release | CI needs the repo public or GitHub billing fixed |
| 1.2.0 widgets | Widget host, picker, stacked placement, settings controls (branch `feat/widgets`, stacked on 1.1.0) | Build on CI, test on the POCO X7, merge after 1.1.0 | Same CI blocker; widget behaviour can only be proven on the phone |

## What is verified, and how

- Unit tests cover the categoriser, suggestions, reorder arithmetic, home layout sizing and
  widget sizing and storage.
- Screen behaviour (gestures, drag feel, wallpaper tint) is checked by hand on the phone.
  See the checklist in [RUNBOOK.md](RUNBOOK.md).

## Known gaps

- CI signs each build with a fresh debug key, so an update needs an uninstall first and the
  layout is lost. A fixed key held in GitHub secrets would fix this.
- Pinned apps beyond the rows that fit are kept but not shown.
- No drag between dock and pinned rows, and none from the drawer.
- Widgets are full width and managed from settings; no touch drag or resize, no previews in the picker.
- Swiping up on top of a widget may not open the drawer, because the widget takes the touch.
