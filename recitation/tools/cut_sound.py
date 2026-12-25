"""Cut a recording at the stops and make what the app downloads: one ZIP file for each surah.

Each phrase becomes a small Opus file with his voice, followed by a silence of the same length in which the
user recites. The ZIP holds these files, named 0.opus, 1.opus and so on, and phrases.txt with a line for each
of them: its first verse, its last verse (the same, unless he joins two verses), its place among the phrases
of the verse, how many phrases the verse has, and how many milliseconds he recites.

Usage: python cut_sound.py RECITER [SURAH ...]
The files go to build/releases, in a folder with the name of the release in reciter.json. When all 114 are
there, it also writes the list of their sizes, download_bytes_RECITER.xml, to build/RECITER. The app needs it
in android/app/src/main/res/values.
"""

import argparse
import os
import subprocess
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

from recitation import FFMPEG, SURAHS, Phrase, Reciter, decode, describe

# A clip starts a little before his voice, and his voice has a little time to fade away.
LEAD_MS = 150
TAIL_MS = 350

SOUND_SAMPLES_PER_MS = 48  # what the listener gets; fewer make his voice dull

# The mode for speech ("voip") would be smaller, but it adds a noise that is easy to hear
OPUS_OPTIONS = ["-application", "audio", "-page_duration", "10000000"]


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("reciter", help="the name of the reciter's folder")
    parser.add_argument("surahs", type=int, nargs="*", default=SURAHS)
    args = parser.parse_args()

    reciter = Reciter(args.reciter)
    options = ["-b:a", f"{reciter.settings['opus_kbps']}k", *OPUS_OPTIONS]
    if "opus_highest_hz" in reciter.settings:
        options += ["-cutoff", str(reciter.settings["opus_highest_hz"])]
    for surah in args.surahs:
        phrases = reciter.read_stops(surah)
        archive = reciter.archive(surah)
        archive.parent.mkdir(parents=True, exist_ok=True)
        write_archive(archive, phrases, decode(reciter.audio(surah), SOUND_SAMPLES_PER_MS), options)
        print(f"Surah {surah}: {len(phrases)} phrases, {archive.stat().st_size / 1e6:.1f} MB", flush=True)

    archives = [reciter.archive(surah) for surah in SURAHS]
    name = "download_bytes_" + args.reciter.replace("-", "_")
    if all(archive.exists() for archive in archives):
        write_sizes(reciter.build / f"{name}.xml", name, archives)


def write_archive(archive: Path, phrases: list[Phrase], samples: np.ndarray, options: list[str]) -> None:
    padded = np.pad(samples, (LEAD_MS * SOUND_SAMPLES_PER_MS, TAIL_MS * SOUND_SAMPLES_PER_MS))
    with ThreadPoolExecutor(os.cpu_count()) as pool:
        clips = list(pool.map(lambda phrase: encode(practice_clip(padded, phrase), options), phrases))
    partial = archive.with_suffix(".part")
    with zipfile.ZipFile(partial, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as target:
        target.writestr("phrases.txt", describe(phrases))
        for index, clip in enumerate(clips):
            target.writestr(f"{index}.opus", clip)
    partial.replace(archive)


def practice_clip(padded: np.ndarray, phrase: Phrase) -> np.ndarray:
    """Return his voice, with a soft start and end, and silence until the clip is twice as long."""
    voice_end_ms = phrase.end_ms + LEAD_MS + TAIL_MS
    voice = padded[phrase.start_ms * SOUND_SAMPLES_PER_MS : voice_end_ms * SOUND_SAMPLES_PER_MS].astype(np.float64)
    fade_in, fade_out = LEAD_MS * SOUND_SAMPLES_PER_MS // 2, TAIL_MS * SOUND_SAMPLES_PER_MS // 2
    voice[:fade_in] *= np.linspace(0, 1, fade_in)
    voice[-fade_out:] *= np.linspace(1, 0, fade_out)
    clip = np.zeros(2 * (phrase.end_ms - phrase.start_ms) * SOUND_SAMPLES_PER_MS, dtype=np.int16)
    clip[: len(voice)] = voice
    return clip


def encode(clip: np.ndarray, options: list[str]) -> bytes:
    command = [FFMPEG, "-v", "error", "-f", "s16le", "-ar", str(SOUND_SAMPLES_PER_MS * 1000), "-ac", "1", "-i", "-"]
    # Without "bitexact" every run would put other random numbers into the files
    command += ["-c:a", "libopus", *options, "-fflags", "+bitexact", "-f", "ogg", "-"]
    return subprocess.run(command, input=clip.tobytes(), capture_output=True, check=True).stdout


def write_sizes(file: Path, name: str, archives: list[Path]) -> None:
    items = "".join(f"        <item>{archive.stat().st_size}</item>\n" for archive in archives)
    array = f'    <integer-array name="{name}">\n{items}    </integer-array>\n'
    file.write_text(
        f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n{array}</resources>\n', encoding="utf-8", newline="\n"
    )


if __name__ == "__main__":
    main()
