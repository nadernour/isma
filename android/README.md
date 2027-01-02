# The Android app

## Setting up

You need Java 17 or newer, Python 3.10 or newer, and the Android SDK with its Command-line Tools. Set `ANDROID_HOME` to the folder of the SDK. On Debian or Ubuntu:

```sh
sudo apt install openjdk-17-jdk python3
export ANDROID_HOME=~/Android/Sdk          # put this line in ~/.profile too
python3 tools/dev.py setup                 # creates the emulators that are missing
```

`setup` also downloads the versions of Android that they need, which are a few GB. The project riyad uses emulators with the same names, so they are only created once. On Windows, write `python` instead of `python3`.

## dev.py

Run it from this folder:

| Command | What it does |
| --- | --- |
| `python3 tools/dev.py run android17` | Builds the app and opens it on an emulator |
| `python3 tools/dev.py run phone release` | Installs the small, final version on your connected phone |
| `python3 tools/dev.py check` | Tests and checks the code without a device |
| `python3 tools/dev.py test` | Tests the app on all the emulators at the same time |
| `python3 tools/dev.py test android7 tablet` | Tests it on some of them |
| `python3 tools/dev.py screenshots` | Takes pictures of every screen, in English, Arabic and Indonesian, light and dark, into `build/screenshots` |

The devices are `android7`, `android10`, `android13`, `android17`, `tablet`, and `phone` for a real one. The tests remove the app from the device together with its downloads, so don't run them on your own phone.

The tests never use the internet. They download a short recitation of plain tones from a server that runs inside the test.

## The signing key

Android only updates an app when the new version is signed with the same key. The key is `isma_keystore.jks`, and its password is in `local.properties`. Both are in this folder but not in git, because this repository is public. **Keep a copy of both files somewhere safe.** To work on another computer, copy them into this folder.

Without them, the final version is signed with the test key of your computer. It works, but it can't update an app that was signed with the real key, so the old one has to be removed first. The same is true when you change between the debug and the final version on one device.

## The code

Everything is in `app/src/main/kotlin/app/isma`:

| Package | What it does |
| --- | --- |
| `data` | Knows the reciters, downloads the surahs with WorkManager, unpacks them, and remembers what the user practises. |
| `playback` | Plays the phrases in a Media3 service, also with the screen off and in the car. |
| `ui` | The screens, written with Jetpack Compose and Material 3. |

`AppContainer` connects them, `AppLanguage` switches between Arabic, English and Indonesian, and `AppTheme` between light, dark and black.

`QuranText` reads the texts and the words of every phrase from the assets. `TranslationFile` reads a translation with its footnotes. Many of them only refer to another verse, like "See footnote to 2:19.", so the app shows that verse too, with the footnote that is meant. Every language says this in its own words, so a new one needs its own small subclass. `english-parts.txt` and `indonesian-parts.txt` say where the translation can be split, so that only the meaning of the recited part is shown. `TextFitTest` lays out every phrase of every reciter on a small phone, so no text is cut off and no button disappears.

Every surah is one Opus file with his whole recitation, and `phrases.txt` tells where each phrase is in it. The player plays every phrase as a clip of that file. In the listening mode a clip ends exactly where the next one starts, so his recitation is not interrupted. To practise, a clip is twice as long as he recites, so "Listen" and "Repeat" are the two halves of it. The recording goes on in the second half, so `TurnRenderer` silences that in the sound itself, exactly to the sample. `SoundTest` records what reaches the speaker and checks both.

The playlist has every phrase once. To repeat a verse, `Repeater` jumps back just before the end of the user's silence, so nothing of the next phrase is heard. It repeats a whole surah in the listening mode in the same way. This happens in the service, so it also works with the screen off.

## The names of the app

| | English | Arabic | Indonesian |
| --- | --- | --- | --- |
| On the phone (`app_name` in `strings.xml`) | Isma Raddid | اسمع ردد | Isma Raddid |
| In the store | Memorize Quran: Listen, Repeat | حفظ القرآن بالتكرار: اسمع ردد | Hafalan Quran: Dengar & Ulangi |

The project is called Isma, and the package `app.isma`. The package can never change once the app is in the store. The page in the store is in all three languages, and says that the app is for people who speak Arabic and for people who don't.

## Adding a reciter

When [recitation/](../recitation/README.md) has published his sound:

1. Copy `download_bytes_RECITER.xml` into `app/src/main/res/values`.
2. Add his name to all three `strings.xml` files.
3. Add him to the list in `data/Reciter.kt`. A test checks that the words of all his phrases are in `app/src/main/assets/words`.
4. Run the tests. `TranslationPartsTest` lists the places where only he stops. [Match them](#matching-a-translation) in every language.

With more than one reciter, his name at the top of the list becomes a button to choose another. The app remembers the choice. There is one place in the whole Quran, so another reciter goes on with the same verse.

## Adding a translation

Choose one that scholars trust, whose owner allows its use in an app, and don't change its words. Those of [QuranEnc](https://quranenc.com) fit both. Ask someone who knows the language to check the result.

1. Put it in `app/src/main/assets/quran/LANGUAGE.txt`, like `english.txt`: first lines with `#` that name its source and version, then lines with the surah, the verse and the text. The first line of a verse is its text, and the others are its footnotes.
2. Make `LANGUAGE-parts.txt` beside it with only its first lines, like those of `indonesian-parts.txt`, and with the same version.
3. In the code, add the language to `AppLanguage.kt`, to `localeFilters` in `app/build.gradle.kts`, and to `translationName` and `readTranslation` in `QuranText.kt`. Its footnotes need a small class in `Translation.kt`. Translate `strings.xml` and `surahs.xml`.
4. In the tests, search for `"id"` and add the new language there too. In `TranslationPartsTest`, no surah is done yet. Run the tests. The app works now, and shows the meaning of whole verses.
5. [Match it](#matching-a-translation), so that the app shows only the meaning of what is recited. This can also come in a later version.

## Matching a translation

`LANGUAGE-parts.txt` says where the translation of a verse can be split. `english-parts.txt` explains its lines and the rules. A new translation has about 6,800 places to match, and a new reciter only adds a few to each. Run everything from this folder; `LANGUAGE` is a name like `indonesian`:

1. `python3 tools/translation_parts.py sheets LANGUAGE` writes worksheets with the places that are missing into `build/matching/LANGUAGE`. Every one is there twice, like `1a` and `1b`.
2. Two people or AI agents match each worksheet, without seeing each other's answers. All they need is in the folder, and `task.md` explains it. For an agent, this is enough: "Your folder is FOLDER. Read task.md there and do what it says, working only in that folder." A worksheet takes an agent a few minutes.
3. Read their reports. They name the doubtful places, and sometimes a mistake in the text.
4. `python3 tools/translation_parts.py compare LANGUAGE` shows where the two differ. Decide by the rules, and correct the wrong answer in its folder, until nothing differs. Two agents can make the same mistake, so this doesn't replace step 7.
5. `python3 tools/translation_parts.py merge LANGUAGE` puts the answers into the list.
6. `python3 tools/translation_parts.py negations LANGUAGE` shows parts that may have lost their "not", like "or backbite each other". Where that is true, write `-` and the reason in the list instead of the first words. Some will be fine. Write the words for "not" of a new language in the script first.
7. Take the surahs out of `notDoneYet` in `TranslationPartsTest`, and run the tests. Then listen to some surahs in the app, with someone who knows the language.

## Trying new sound before it is published

Start a server on your computer, from the folder `recitation`. Only the debug version accepts it, because it isn't encrypted.

```sh
python3 -m http.server 8000 --directory build/releases
```

An emulator reaches your computer at the address `10.0.2.2`:

```sh
./gradlew installDebug -Pisma.soundUrl=http://10.0.2.2:8000/
```

A phone reaches it through a USB cable, after `adb reverse tcp:8000 tcp:8000`, at `http://localhost:8000/`.
