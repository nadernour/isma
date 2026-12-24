# The recitations

This project turns a recording of the whole Quran into the sound files of the app. It works without the app, on Linux and Windows.

Every reciter has a folder, such as `minshawi-1967`:

- `reciter.json` says where his recording is and how to find his stops.
- `stops/` has a file for each surah with every phrase he recites: its verses, and where it starts and ends in the recording. Everything else is made from these files, so a wrong stop is corrected here.

`build/` is not in git. It has the downloads and the finished sound, and can be made again.

## Setting up

You need Python 3.11 or newer. `ffmpeg`, which reads and writes the sound, is installed with the rest. Run everything from this folder:

```sh
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
```

On Windows it is `.venv/Scripts` instead of `.venv/bin`. Publishing also needs GitHub's program `gh`, logged in with `gh auth login`.

## The steps

```sh
.venv/bin/python tools/find_stops.py minshawi-1967     # 1. find his stops
.venv/bin/python tools/check_stops.py minshawi-1967    # 2. check them with speech recognition
.venv/bin/python tools/cut_sound.py minshawi-1967      # 3. cut the sound into ZIP files
.venv/bin/python tools/upload.py minshawi-1967         # 4. publish them as a release
```

Add numbers to the first three to work on some surahs only, for example `find_stops.py minshawi-1967 1 112`.

1. **Find.** A stop is a moment that is much quieter than his voice. Surahs that already have a file are left alone, unless you name them.
2. **Check.** A speech recognition model writes down what it hears in every phrase, and that is compared with the text of the Quran. Phrases that don't end with a word are listed in `build/RECITER/odd_phrases.txt`. This is the only step that wants an NVIDIA graphics card: an RTX 3060 needs a few hours for the whole Quran. The first time, the model is downloaded (1.6 GB). For al-Minshawi it lists 15 phrases, and all of them are spelling mistakes of the model.
3. **Cut.** Every phrase becomes a small Opus file, followed by silence for as long as he recited.
4. **Publish.** It first checks that the files fit the stops.

**Never change or delete a release.** Installed apps keep downloading from the one they were built with, so new files need a new name in `reciter.json`. For the same reason this repository must stay public.

## Choosing a recording

- **Beautiful to listen to**, because the same recording is for listening and for practising.
- **No echo.** It covers his stops, so they can't be found reliably, and it blurs the last letter that the user has to repeat. Some sheikhs have one recording with echo and one without.
- **The whole Quran, from one source, with the times of the verses.** [This list](https://www.mp3quran.net/api/v3/ayat_timing/reads) has the recordings of mp3quran.net that have them.
- **Allowed.** Check who owns the recording before you publish it.

## Adding a reciter

1. Make a folder with a `reciter.json`, copied from `minshawi-1967`, and change it:

   | Setting | What it means |
   | --- | --- |
   | `name` | His name, and which recording it is |
   | `release` | The name of his release on GitHub |
   | `audio_url`, `verse_times_url` | Where a surah and the times of its verses are; `read=` is the number in the list above |
   | `surahs_with_opening` | Surahs that he opens with "a'udhu billah", which is left out because it isn't part of the Quran |
   | `late_verse_times` | Corrections, where the published times don't fit the recording |
   | `opus_kbps` | The size of the sound. In a listening test with al-Minshawi, 32 was the smallest that sounded like the original; 24 had a trace of noise, and 16 clearly had noise |
   | `quiet_db` | How much quieter than his voice a stop is |
   | `shortest_stop_ms`, `shortest_stop_after_verse_ms` | How long it is at least |

2. Start with a few surahs, such as 1, 55 and 78: find the stops, check them, cut the sound and listen to it. Change the settings until the stops are right. Compare the sound with the recording too.
3. Do the whole Quran, look at every odd phrase, and publish.
4. [Add him to the app.](../android/README.md#adding-a-reciter)
