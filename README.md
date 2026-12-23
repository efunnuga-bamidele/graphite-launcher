# Graphite Launcher

A dark, quiet Android home screen with apps sorted into categories automatically.
Built for the Poco X7 (1220 × 2712, Android 14/15) and works on any phone running Android 8 or newer.

<p>
  <img src="docs/home.png" width="240" alt="Home screen">
  <img src="docs/drawer.png" width="240" alt="App drawer grouped by category">
  <img src="docs/settings.png" width="240" alt="Settings">
</p>

## What it does

- **Home**: clock, date, battery and next alarm; a search bar; a dock of up to five apps.
  Your phone wallpaper shows behind it, softly dimmed.
- **App drawer**: swipe up anywhere. Apps are grouped into Communication, Social, Productivity,
  Entertainment, Photos & Camera, Games, Finance, Shopping & Food, Travel & Maps, Health & Lifestyle,
  News & Reading, Tools and System. Tap a chip to see one group, or switch to a plain A–Z list.
- **Search**: tap the search bar and type. Enter opens the first match; there is also a web search row.
- **Uniform icons**: every icon is cut to the same squircle (or rounded square, or circle) with a
  hairline edge, at full resolution.
- **Suggested**: a row of apps you usually open around this time of day. It is learned on the phone
  from what you open in the launcher and never leaves it.
- **Pinned**: keep up to six rows of your own apps on the home screen (as many as fit).
- **Widgets**: add widgets from your other apps between the clock and your apps. Add, move,
  resize and remove them in Graphite settings › Widgets.
- **Drag to reorder**: long-press a pinned or dock app and move it to a new place.
- **Long-press an app and let go**: app shortcuts, add to dock, pin to home, move earlier or later,
  change its category, hide it, app info, uninstall.
- **Long-press the home screen** (or the gear in the drawer): accent colour, icon size (small, medium, large),
  icon shape, 4 to 6 apps per row, wallpaper on/off, notification dots.
- **Swipe down** on the home screen to open notifications.

## Install

1. Download the APK from the [latest release](../../releases/latest) on the phone and open it.
   Allow "install unknown apps" for your browser or file manager if asked.
2. Press the Home button and choose **Graphite**, then **Always**.
   If Android doesn't ask: Settings › Apps › Default apps › Home app.

Notes for Xiaomi / Poco (HyperOS):

- HyperOS may show a warning when changing the default launcher. That is expected for any third-party launcher.
- On some HyperOS versions full-screen gesture navigation is limited with third-party launchers. If
  swipe-home stops working, switch to the three-button bar in Settings › Home screen › System navigation.
- Notification dots need notification access: Graphite settings › Notification dots.
- The first widget you add brings up an Android prompt asking to let Graphite create widgets. Some
  Xiaomi system widgets only work in the stock launcher and will not appear in the list.

## Build

Needs JDK 17 and the Android SDK (platform 35).

```bash
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`. Release builds are signed
with the local debug key so they install directly for testing; an APK built on another machine has
a different key, so uninstall the old one first. Use a real keystore before distributing.

## Not included yet

- Dragging or resizing widgets by touch (use the buttons in settings), and widgets side by side
- Dragging an app between the dock and the pinned rows, or out of the drawer
- Icon packs and folders

Project notes live in [`docs/`](docs): [state](docs/PROJECT_STATE.md), [runbook](docs/RUNBOOK.md),
[decisions](docs/ADR) and the [changelog](CHANGELOG.md).

## Permissions

| Permission | Why |
| --- | --- |
| `QUERY_ALL_PACKAGES` | List installed apps |
| `EXPAND_STATUS_BAR` | Swipe down to open notifications |
| `REQUEST_DELETE_PACKAGES` | Offer *Uninstall* in the app menu |
| Notification access (optional) | Show a dot on apps with notifications. Only package names are read. |

The launcher has no internet permission.
