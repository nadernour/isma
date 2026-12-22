# Talqeen

An Android app for memorizing the Quran with Sheikh Muhammad Siddiq al-Minshawi. He recites a phrase, then the app is silent for as long as he needed, so that you can recite it back.

- **His own stops.** A phrase ends only where he stops in his murattal of 1967, so its last word always sounds the way it should at a stop.
- **Long phrases are not cut.** They are practised three times instead. You choose how often, and what counts as long.
- **Small, and offline after the download.** The app has about 2 MB. Each surah is downloaded once, and plays without internet from then on.
- **Android 7.0 and newer**, on phones and tablets, and in the car with Android Auto. In English and Arabic.

## Build and test

You need JDK 17 or newer and the Android SDK.

```sh
./gradlew installRelease              # install the app
./gradlew test lint                   # check it on the computer
./gradlew connectedDebugAndroidTest   # check it on the connected phone or emulator
```

The tests on a phone never use the internet. They download a short recitation of plain tones from a server that runs inside the test.

On Android 7, uninstall the app before you run them. Gradle can't replace an installed app there, and skips the tests without an error.

## The code

Everything is in `app/src/main/kotlin/app/talqeen`:

| Package | What it does |
| --- | --- |
| `data` | Downloads the surahs with WorkManager, unpacks them, and remembers what the user practises. |
| `playback` | Plays the phrases in a Media3 service, also with the screen off and in the car. |
| `ui` | The screens, written with Jetpack Compose and Material 3. |

`AppContainer` connects them.

The app never cuts or times any sound itself. Every phrase is a small Opus file with his voice in the first half and silence in the second half, so "Listen" and "Your turn" are the two halves of a file.

## The recitation

The sound is in the [releases](https://github.com/nadernour/talqeen/releases) of this repository, with one ZIP file for each surah. `gradle.properties` names the release that the app downloads from.

`tools/prepare_recitation.py` makes these files: it fetches the recording from [mp3quran.net](https://mp3quran.net), finds the sheikh's stops, and cuts it there.

```sh
pip install numpy                                       # it also needs ffmpeg
python tools/prepare_recitation.py build/surahs         # all 114 surahs
cp build/surahs/download_bytes.xml app/src/main/res/values/
```

Publish new files as a new release and set it in `gradle.properties`. Installed apps keep downloading from the release they were built with, so never change or delete an old one, and keep this repository public.

```sh
gh release create sound-v2 build/surahs/*.zip --title "Sound files, version 2" --latest=false
```

To try new files before that, start a server on your computer. Only the debug version accepts it, because it isn't encrypted.

```sh
python -m http.server 8000 --directory build/surahs
```

An emulator reaches your computer at the address `10.0.2.2`:

```sh
./gradlew installDebug "-Ptalqeen.recitationUrl=http://10.0.2.2:8000/"
```

A phone reaches it through a USB cable. `adb` is in the `platform-tools` folder of the Android SDK.

```sh
adb reverse tcp:8000 tcp:8000
./gradlew installDebug "-Ptalqeen.recitationUrl=http://localhost:8000/"
```
