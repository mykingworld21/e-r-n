# EMIL - Risks & News

Live content and source code for the "EMIL - Risks & News" Android app.

The app is a thin shell. Every time it opens (or you tap Refresh) it downloads:

- `ui/index.html` — the screens and layout
- `data.json` — the risk register, key figures, "what's new" and latest news

from `https://raw.githubusercontent.com/mykingworld21/e-r-n/main/`. A download is only kept if it passes checks
(complete file, valid structure), so a bad or partial download never replaces the last good copy.
Offline, the app shows the last good download; on a fresh install with no internet it shows the copy built into the APK.

Rules for editing:
- `ui/index.html` must keep the last line `<!--EMIL-UI-END-->` and the `emil-min-shell` meta tag (currently 2).
  If a layout needs a newer app, raise `emil-min-shell`; older apps then keep their cached layout instead of breaking.
- `data.json` must stay valid JSON with a non-empty `risks` array and an `updated` date.
- `app/build.sh` builds the APK with the Android SDK command-line tools (no Gradle). Sign with the same key for updates.

`data.json` is refreshed every morning by a scheduled news scan. Built from public information only.
