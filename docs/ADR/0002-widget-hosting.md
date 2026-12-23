# ADR 0002: Host widgets with the platform AppWidgetHost, managed from settings

Date: 2026-12-23. Status: accepted.

## Context

The home screen should show widgets from other apps. Android offers one supported route for a
launcher: `AppWidgetHost` and `AppWidgetManager`. A widget view is a classic Android view that
takes touches itself, which competes with the launcher's own gestures (swipe up for the drawer,
long-press for settings, drag to reorder).

## Decision

- Use `AppWidgetHost` with one host id. Binding uses `bindAppWidgetIdIfAllowed`, falling back to
  the system `ACTION_APPWIDGET_BIND` prompt. No new manifest permission.
- A widget's own setup screen runs through `startAppWidgetConfigureActivityForResult`, with the
  Android 14 background-start opt-in. Setup is skipped when the widget marks it optional.
- Widgets are full width and stacked in a column between the clock and the apps. Height is a
  whole number of 64dp rows, from 1 to 6.
- Moving, resizing and removing are done with buttons in settings, not by touching the widget.
- The stack scrolls only when it overflows, and reserves at most 60% of the middle area when
  the number of pinned app rows is worked out.
- The saved list is `id|rows|provider` lines in SharedPreferences (`WidgetLayout.encode`).

## Consequences

- No gesture handling is layered on top of widget views, so widget taps and scrolling lists
  behave as their apps intend.
- Swiping up on a widget may not open the drawer. The apps, search bar and dock always do.
- No free placement, side-by-side widgets or touch resize. These can follow once the basics
  are proven on the phone.
- If Graphite's data is cleared, old widget ids are left with the system until uninstall.
