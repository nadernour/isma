"""Find where a reciter stops, and write it to the stops folder of the reciter: one JSON file for each surah.

A phrase is what he recites between two stops. A stop is a moment that is much quieter than his voice.
The settings for that are in reciter.json, because they depend on the reciter and the recording.

Usage: python find_stops.py RECITER [SURAH ...]
Without surahs it does those that have no file yet, so it never undoes a correction made by hand.
"""

import argparse
import json
import os
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np

from recitation import SAMPLES_PER_MS, SURAHS, Phrase, Reciter, decode

STEP_MS = 10
VOICE_HZ = (100, 4_000)  # old tapes hum below the voice, also when he is silent
VERSE_TIME_ERROR_MS = 900  # how far a published verse time can be from his real stop
LONGEST_CLICK_MS = 50  # sounds up to this long inside a pause are clicks
SHORTEST_PHRASE_MS = 500  # shorter sounds between two stops are breaths
LATEST_LETTER_MS = 700  # but this soon after his voice they are its last letter, like the Qaf of "al-Haqq"

SURAHS_WITHOUT_VERSE_0 = (1, 9)  # the basmala is verse 1 of surah 1, and surah 9 has none


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("reciter", help="the name of the reciter's folder")
    parser.add_argument("surahs", type=int, nargs="*")
    args = parser.parse_args()

    reciter = Reciter(args.reciter)
    surahs = args.surahs or [surah for surah in SURAHS if not reciter.stops_file(surah).exists()]
    with ProcessPoolExecutor(min(6, os.cpu_count())) as pool:
        for surah, count in zip(surahs, pool.map(find_stops, [args.reciter] * len(surahs), surahs)):
            print(f"Surah {surah}: {count} phrases", flush=True)


def find_stops(reciter_name: str, surah: int) -> int:
    reciter = Reciter(reciter_name)
    samples = decode(reciter.audio(surah))
    late = reciter.settings["late_verse_times"].get(str(surah))
    verse_starts = read_verse_starts(reciter.verse_times(surah), late, len(samples) // SAMPLES_PER_MS)
    if 0 not in verse_starts and surah not in SURAHS_WITHOUT_VERSE_0:  # some published times leave it out
        verse_starts = {0: 0, **verse_starts}
    phrases = find_phrases(samples, verse_starts, reciter.settings)
    if surah in reciter.settings["surahs_with_opening"]:
        del phrases[0]
    if surah in reciter.settings.get("surahs_with_closing", []):  # "sadaqa Allahu al-Azim" isn't part of the Quran
        del phrases[-1]
    reciter.write_stops(surah, phrases)
    return len(phrases)


def read_verse_starts(times: Path, late: dict[str, int] | None, duration_ms: int) -> dict[int, int]:
    """Return when every verse starts, in ms. Verse 0 is the basmala before verse 1."""
    verses = json.loads(times.read_text(encoding="utf-8"))
    starts = {int(verse["ayah"]): verse["start_time"] for verse in verses}
    if late and verses[-1]["end_time"] > duration_ms:  # not when the published times have been corrected
        starts |= {verse: start - late["late_ms"] for verse, start in starts.items() if verse >= late["from_verse"]}
    return starts


def find_phrases(samples: np.ndarray, verse_starts: dict[int, int], settings: dict) -> list[Phrase]:
    level = loudness(samples)
    starts = {verse: start // STEP_MS for verse, start in verse_starts.items()}
    first_verse = min(starts)
    starts[first_verse] = 0
    pauses = find_pauses(level, list(starts.values()), settings["quiet_db"])

    stops = {pause for pause in pauses if length_ms(pause) >= settings["shortest_stop_ms"]}
    stops |= {pause for pause in pauses if pause[0] == 0 or pause[1] == len(level)}  # before and after he recites
    for verse in starts.keys() - {first_verse}:
        pause = pause_near(starts[verse], pauses, settings["shortest_stop_after_verse_ms"])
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


def find_pauses(level: np.ndarray, verse_starts: list[int], quiet_db: int) -> list[tuple[int, int]]:
    """Return every quiet moment, compared with his voice in the same verse."""
    quiet = np.zeros(len(level), dtype=bool)
    for start, end in zip(verse_starts, verse_starts[1:] + [len(level)]):
        voice = np.percentile(level[start:end], 90)
        quiet[start:end] = level[start:end] < voice - quiet_db
    for click in runs(~quiet):
        if length_ms(click) <= LONGEST_CLICK_MS:
            quiet[slice(*click)] = True
    return runs(quiet)


def pause_near(verse_start: int, pauses: list[tuple[int, int]], shortest_ms: int) -> tuple[int, int] | None:
    """Return his stop before this verse, or None if he joins it to the one before."""

    def distance_ms(pause: tuple[int, int]) -> int:
        return max(pause[0] - verse_start, verse_start - pause[1], 0) * STEP_MS

    stops = [pause for pause in pauses if length_ms(pause) >= shortest_ms]
    nearest = min(stops, key=distance_ms)
    return nearest if distance_ms(nearest) < VERSE_TIME_ERROR_MS else None


def voices_between(stops: set[tuple[int, int]], length: int) -> list[tuple[int, int]]:
    stopped = np.zeros(length, dtype=bool)
    for stop in stops:
        stopped[slice(*stop)] = True
    voices: list[tuple[int, int]] = []
    for sound in runs(~stopped):
        if length_ms(sound) >= SHORTEST_PHRASE_MS:
            voices.append(sound)
        elif voices and length_ms((voices[-1][1], sound[0])) <= LATEST_LETTER_MS:
            voices[-1] = (voices[-1][0], sound[1])
    return voices


def runs(mask: np.ndarray) -> list[tuple[int, int]]:
    """Return the start and end of every run of True."""
    edges = np.diff(np.concatenate([[0], mask.astype(int), [0]]))
    return list(zip(np.where(edges == 1)[0].tolist(), np.where(edges == -1)[0].tolist()))


def length_ms(run: tuple[int, int]) -> int:
    return (run[1] - run[0]) * STEP_MS


if __name__ == "__main__":
    main()
