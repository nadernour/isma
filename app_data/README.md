# The app's data

Everything that the app shows and plays, apart from its own screens, with the tools that make it:

- `assets/` is built into the app as it is, so nothing needs to be copied:
  - `quran/` has the Arabic text and the translations. They are published texts and must not be changed. The files that end with `-parts.txt` say where a translation can be split.
  - `words/` has which words every phrase of a reciter has.
- [recitation/](recitation/README.md): where the sheikh stops, and the tools that find the stops, check them, cut the sound, find its words and publish it. The sound isn't in the app, which downloads it from the [releases](https://github.com/nadernour/isma/releases).
- [translations/](translations/README.md): the tools that match a translation to what the sheikhs recite.

What the app needs for a new reciter or language is in [its README](../android/README.md#adding-a-reciter).
