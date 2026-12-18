# EMIL - Risks & News

Live data and source code for the "EMIL - Risks & News" Android app.

- `data.json` is the risk register, key figures, "what's new" and latest news on Essel Mining & Industries Limited. The app downloads it from
  `https://raw.githubusercontent.com/mykingworld21/e-r-n/main/data.json` every time it opens and keeps the last download for offline use.
- `app/` holds the Android source. `app/build.sh` builds the APK with the Android SDK command-line tools (no Gradle needed).
- `data.json` is refreshed every morning by a scheduled news scan. Each refresh updates `updated` and adds entries to `whatsnew` and `news`.

Built from public information only. Scores are analytical judgments, not company statements.
