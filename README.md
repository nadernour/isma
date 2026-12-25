# Isma Raddid (اسمع ردد)

Its name means "listen, repeat". The project itself is called Isma.

An Android app for memorizing the Quran with a great sheikh: Muhammad Siddiq al-Minshawi, Mahmoud Khalil al-Husary, Abdul Basit Abdul Samad, Ali Jaber or Muhammad Ayyub. He recites a phrase, then the app is silent for as long as he needed, so that you can recite it back.

- **His own stops.** A phrase ends only where he stops in his recording, so its last word always sounds the way it should at a stop.
- **Long phrases are not cut.** They are practised three times instead. You choose how often, and what counts as long.
- **Practise or listen.** One switch turns the silence off, for when you only want to listen. A whole surah is followed by the next one you have downloaded.
- **Small, and offline after the download.** The app has about 2 MB. Each surah is downloaded once, and plays without internet from then on.
- **Arabic and English**.
- **Android 7.0 and newer**, on phones and tablets, and in the car with Android Auto.

## What's in the repository

- [android/](android/README.md): the app, its tests, and one script to build, run and test it
- [recitation/](recitation/README.md): where the sheikh stops, and the tools that find the stops, check them, cut the sound and publish it

The two are separate. The app only needs the finished sound files, which it downloads from the [releases](https://github.com/nadernour/isma/releases) of this repository.
