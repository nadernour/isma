"""Prepare the recitation that the app downloads: one ZIP file for each surah.

The source is Muhammad Siddiq al-Minshawi's recording of 1967 on mp3quran.net, together with the times
of its verses. A surah is cut wherever he stops. What he recites between two stops becomes a small Opus
file with his voice, followed by a silence of the same length in which the user recites.

The ZIP holds these files, named 0.opus, 1.opus and so on, and phrases.txt with a line for each of them:
its first verse, its last verse (the same, unless he joins two verses), its place among the phrases of
the verse, how many phrases the verse has, and how many milliseconds he recites.

Usage: python prepare_recitation.py OUTPUT_FOLDER [SURAH ...]
Without surahs it prepares all 114. When the folder has all of them, it also gets download_bytes.xml, the
list of their sizes for app/src/main/res/values. Needs numpy and ffmpeg.
"""

import argparse
import json
import os
import shutil
import subprocess
import urllib.request
import zipfile
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from pathlib import Path

import numpy as np

AUDIO_URL = "https://cdn.mp3quran.net/audio/muhammad-minshawi/r4/{surah:03d}.mp3"
VERSE_TIMES_URL = "https://www.mp3quran.net/api/v3/ayat_timing?surah={surah}&read=10924"

# He opens these surahs with "I seek refuge in God from the accursed Satan". It is left out because it is
# not part of the Quran.
SURAHS_WITH_OPENING = {1, 22, 24, 39, 49, 64, 79}

# The sound of surah 48 was replaced on 16 December 2026, but not the times of its verses. From verse 12
# on they are late by this much.
SURAH_48_DELAY_MS = 124_330

SAMPLES_PER_MS = 16  # the recording has almost nothing above 8 kHz
STEP_MS = 10
VOICE_HZ = (100, 4_000)  # the tape hums below his voice, also when he is silent

# He stops where it is this much quieter than his voice, for at least this long. Shorter quiet moments
# are closed letters inside or between words. After a verse he sometimes takes only a quick breath.
QUIET_DB = 20
SHORTEST_STOP_MS = 500
SHORTEST_STOP_AFTER_VERSE_MS = 300
VERSE_TIME_ERROR_MS = 900  # how far a published verse time can be from his real stop

LONGEST_CLICK_MS = 50  # sounds up to this long inside a pause are clicks
SHORTEST_PHRASE_MS = 500  # shorter sounds between two stops are breaths

# A clip starts a little before his voice, and his voice has a little time to fade away.
LEAD_MS = 150
TAIL_MS = 350

OPUS_OPTIONS = ["-b:a", "16k", "-application", "voip", "-frame_duration", "60", "-page_duration", "10000000"]


@dataclass
class Phrase:
    first_verse: int  # 0 is the basmala before verse 1
    last_verse: int  # the same verse, unless he joins verses without stopping
    start_ms: int
    end_ms: int


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("output", type=Path)
    parser.add_argument("surahs", type=int, nargs="*", default=range(1, 115))
    parser.add_argument("--sources", type=Path, default=Path("build/recitation"), help="where downloads are kept")
    parser.add_argument("--ffmpeg", default="ffmpeg")
    args = parser.parse_args()

    args.output.mkdir(parents=True, exist_ok=True)
    for surah in args.surahs:
        audio = fetch(AUDIO_URL.format(surah=surah), args.sources / f"{surah:03d}.mp3")
        times = fetch(VERSE_TIMES_URL.format(surah=surah), args.sources / f"{surah:03d}.json")
        samples = decode(audio, args.ffmpeg)
        phrases = find_phrases(samples, read_verse_starts(times, surah, len(samples) // SAMPLES_PER_MS))
        if surah in SURAHS_WITH_OPENING:
            del phrases[0]
        archive = args.output / f"{surah:03d}.zip"
        write_archive(archive, phrases, samples, args.ffmpeg)
        print(f"{archive}: {len(phrases)} phrases, {archive.stat().st_size / 1e6:.1f} MB")

    archives = [args.output / f"{surah:03d}.zip" for surah in range(1, 115)]
    if all(archive.exists() for archive in archives):
        write_sizes(args.output / "download_bytes.xml", archives)


def fetch(url: str, file: Path) -> Path:
    if not file.exists():
        file.parent.mkdir(parents=True, exist_ok=True)
        partial = file.with_suffix(".part")
        request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
        with urllib.request.urlopen(request) as response, partial.open("wb") as target:
            shutil.copyfileobj(response, target)
        partial.replace(file)
    return file


def read_verse_starts(times: Path, surah: int, duration_ms: int) -> dict[int, int]:
    """Return when every verse starts, in ms. Verse 0 is the basmala before verse 1."""
    verses = json.loads(times.read_text(encoding="utf-8"))
    starts = {int(verse["ayah"]): verse["start_time"] for verse in verses}
    if surah == 48 and verses[-1]["end_time"] > duration_ms:
        starts |= {verse: start - SURAH_48_DELAY_MS for verse, start in starts.items() if verse >= 12}
    return starts


def decode(audio: Path, ffmpeg: str) -> np.ndarray:
    command = [ffmpeg, "-v", "error", "-i", audio, "-ac", "1", "-ar", str(SAMPLES_PER_MS * 1000)]
    command += ["-f", "s16le", "-"]
    return np.frombuffer(subprocess.run(command, capture_output=True, check=True).stdout, dtype=np.int16)


def find_phrases(samples: np.ndarray, verse_starts: dict[int, int]) -> list[Phrase]:
    level = loudness(samples)
    starts = {verse: start // STEP_MS for verse, start in verse_starts.items()}
    first_verse = min(starts)
    starts[first_verse] = 0
    pauses = find_pauses(level, list(starts.values()))

    stops = {pause for pause in pauses if length_ms(pause) >= SHORTEST_STOP_MS}
    for verse in starts.keys() - {first_verse}:
        pause = pause_near(starts[verse], pauses)
        if pause:
            stops.add(pause)
            starts[verse] = pause[1]

    phrases = []
    for start, end in voices_between(stops, len(level)):
        begun = [verse for verse, verse_start in starts.items() if verse_start < end]
        begun_before = [verse for verse in begun if starts[verse] <= start]
        phrases.append(Phrase(begun_before[-1], begun[-1], start * STEP_MS, end * STEP_MS))
    return phrases


def loudness(samples: np.ndarray) -> np.ndarray:
    """Return how loud the frequencies of his voice are at every step, in dB, measured over two steps."""
    step = STEP_MS * SAMPLES_PER_MS
    frames = np.lib.stride_tricks.sliding_window_view(samples, 2 * step)[::step]
    window = np.hanning(2 * step) / 32768
    lowest, highest = (hz * 2 * STEP_MS // 1000 for hz in VOICE_HZ)
    energy = [
        (np.abs(np.fft.rfft(part * window)[:, lowest : highest + 1]) ** 2).mean(axis=1)
        for part in np.array_split(frames, len(frames) // 10_000 + 1)
    ]
    return 10 * np.log10(np.concatenate(energy) + 1e-10)


def find_pauses(level: np.ndarray, verse_starts: list[int]) -> list[tuple[int, int]]:
    """Return every quiet moment, compared with his voice in the same verse."""
    quiet = np.zeros(len(level), dtype=bool)
    for start, end in zip(verse_starts, verse_starts[1:] + [len(level)]):
        voice = np.percentile(level[start:end], 90)
        quiet[start:end] = level[start:end] < voice - QUIET_DB
    for click in runs(~quiet):
        if length_ms(click) <= LONGEST_CLICK_MS:
            quiet[slice(*click)] = True
    return runs(quiet)


def pause_near(verse_start: int, pauses: list[tuple[int, int]]) -> tuple[int, int] | None:
    """Return his stop before this verse, or None if he joins it to the one before."""

    def distance_ms(pause: tuple[int, int]) -> int:
        return max(pause[0] - verse_start, verse_start - pause[1], 0) * STEP_MS

    stops = [pause for pause in pauses if length_ms(pause) >= SHORTEST_STOP_AFTER_VERSE_MS]
    nearest = min(stops, key=distance_ms)
    return nearest if distance_ms(nearest) < VERSE_TIME_ERROR_MS else None


def voices_between(stops: set[tuple[int, int]], length: int) -> list[tuple[int, int]]:
    stopped = np.zeros(length, dtype=bool)
    for stop in stops:
        stopped[slice(*stop)] = True
    return [voice for voice in runs(~stopped) if length_ms(voice) >= SHORTEST_PHRASE_MS]


def runs(mask: np.ndarray) -> list[tuple[int, int]]:
    """Return the start and end of every run of True."""
    edges = np.diff(np.concatenate([[0], mask.astype(int), [0]]))
    return list(zip(np.where(edges == 1)[0].tolist(), np.where(edges == -1)[0].tolist()))


def length_ms(run: tuple[int, int]) -> int:
    return (run[1] - run[0]) * STEP_MS


def write_archive(archive: Path, phrases: list[Phrase], samples: np.ndarray, ffmpeg: str) -> None:
    padded = np.pad(samples, (LEAD_MS * SAMPLES_PER_MS, TAIL_MS * SAMPLES_PER_MS))
    with ThreadPoolExecutor(os.cpu_count()) as pool:
        clips = list(pool.map(lambda phrase: encode(practice_clip(padded, phrase), ffmpeg), phrases))
    with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as target:
        target.writestr("phrases.txt", describe(phrases))
        for index, clip in enumerate(clips):
            target.writestr(f"{index}.opus", clip)


def describe(phrases: list[Phrase]) -> str:
    phrases_in_verse = Counter(phrase.first_verse for phrase in phrases)
    so_far = Counter()
    lines = []
    for phrase in phrases:
        verse = phrase.first_verse
        so_far[verse] += 1
        recited_ms = phrase.end_ms - phrase.start_ms
        lines.append(f"{verse} {phrase.last_verse} {so_far[verse]} {phrases_in_verse[verse]} {recited_ms}\n")
    return "".join(lines)


def practice_clip(padded: np.ndarray, phrase: Phrase) -> np.ndarray:
    """Return his voice, with a soft start and end, and silence until the clip is twice as long."""
    voice_end_ms = phrase.end_ms + LEAD_MS + TAIL_MS
    voice = padded[phrase.start_ms * SAMPLES_PER_MS : voice_end_ms * SAMPLES_PER_MS].astype(np.float64)
    fade_in, fade_out = LEAD_MS * SAMPLES_PER_MS // 2, TAIL_MS * SAMPLES_PER_MS // 2
    voice[:fade_in] *= np.linspace(0, 1, fade_in)
    voice[-fade_out:] *= np.linspace(1, 0, fade_out)
    clip = np.zeros(2 * (phrase.end_ms - phrase.start_ms) * SAMPLES_PER_MS, dtype=np.int16)
    clip[: len(voice)] = voice
    return clip


def encode(clip: np.ndarray, ffmpeg: str) -> bytes:
    command = [ffmpeg, "-v", "error", "-f", "s16le", "-ar", str(SAMPLES_PER_MS * 1000), "-ac", "1", "-i", "-"]
    command += ["-c:a", "libopus", *OPUS_OPTIONS, "-f", "ogg", "-"]
    return subprocess.run(command, input=clip.tobytes(), capture_output=True, check=True).stdout


def write_sizes(file: Path, archives: list[Path]) -> None:
    items = "".join(f"        <item>{archive.stat().st_size}</item>\n" for archive in archives)
    array = f'    <integer-array name="download_bytes">\n{items}    </integer-array>\n'
    file.write_text(
        f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n{array}</resources>\n', encoding="utf-8", newline="\n"
    )


if __name__ == "__main__":
    main()
