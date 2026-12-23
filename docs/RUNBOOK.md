# Runbook

## Build

Needs JDK 17 and the Android SDK (platform 35).

```bash
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`.

CI (`.github/workflows/build.yml`) runs the same two steps on every push to `main` and on every
pull request, and attaches the APK to the run as `graphite-launcher-apk`.

## Install a test build

1. Download the APK on the phone and open it.
2. If it refuses to install over an older build, uninstall Graphite first. Builds from different
   machines are signed with different debug keys. Uninstalling clears the dock, pins and settings.
3. Press Home and choose **Graphite**, then **Always**.

## Go back to the stock launcher

Settings › Apps › Default apps › Home app, and choose the system launcher. Nothing else changes.

## Phone test checklist (1.1.0)

- [ ] Tap an app on home and in the dock: it opens.
- [ ] Long-press a pinned app and let go without moving: the menu opens.
- [ ] Long-press a pinned app and drag: it follows the finger, the others slide aside, and the
      new order stays after release and after a restart of the launcher.
- [ ] Same for a dock app.
- [ ] Swipe up from the home screen still opens the drawer; swipe down still opens notifications.
- [ ] Long-press on empty home space still opens settings.
- [ ] Settings › Icon size: Small, Medium and Large each change home, dock and drawer.
- [ ] Settings › Apps per row: 4, 5 and 6 all look right, with labels on and off.
- [ ] Wallpaper shows with readable labels; turning it off gives the dark background.
- [ ] Pin more apps than fit: the screen does not overlap the clock.

## Phone test checklist (1.2.0 widgets)

- [ ] Settings › Widgets › Add a widget lists widgets grouped by app.
- [ ] Adding the first widget shows Android's permission prompt; allowing it places the widget.
- [ ] A widget with its own setup screen (for example a clock or weather widget) opens that
      screen, and appears on home after setup. Cancelling setup adds nothing.
- [ ] Widgets update while the launcher is open, and tapping one opens its app.
- [ ] Move up, Move down, Taller, Shorter and Remove all work and survive a launcher restart.
- [ ] With several tall widgets the stack scrolls and the apps, search bar and dock stay visible.
- [ ] Swipe up from the apps, search bar or dock still opens the drawer.
- [ ] Uninstall an app whose widget is on home: a "no longer available" tile shows and can be removed.

## Release

1. Merge the PR into `main` once the checklist passes.
2. Move the `[x.y.z] - unreleased` heading in `CHANGELOG.md` to the release date.
3. Create a GitHub release tagged `vX.Y.Z` on `main` and attach the APK from the CI run.
