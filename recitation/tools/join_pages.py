"""Make one sound file for each surah from a recording that has a file for every page of the Quran.

These recordings have the same clip of the basmala before every surah, but not when a surah starts at the top of a page.
So a surah starts either with that clip or with a page. Which one it is shows a second copy of the recording, which has a
file for every surah and can have a worse sound. Where the basmala is missing, the clip is added. Verses that are missing
in the pages come from the second copy: missing_from_pages in reciter.json says where they are in it.

Usage: python join_pages.py RECITER
reciter.json needs pages_url, surahs_url, and basmala, which says where the clip is. The files go to the build folder.
"""

import argparse
import subprocess
from bisect import bisect_right
from concurrent.futures import ProcessPoolExecutor
from functools import partial
from itertools import accumulate
from pathlib import Path

import numpy as np

from find_stops import STEP_MS, SURAHS_WITHOUT_VERSE_0, find_phrases, loudness
from recitation import FFMPEG, SAMPLES_PER_MS, SURAHS, Reciter, decode, fetch

PAGES = range(1, 605)
SOUND_SAMPLES_PER_MS = 24  # as much as the pages have
SAME_CLIP = 0.95  # 1 is the same sound
SEARCH_MS = 300_000  # how far a surah can be from the place where the second copy has it
FIRST_WORDS_MS = 8_000  # how much of a surah is compared, at most
PAUSE_MS = 900  # around a basmala


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("reciter", help="the name of the reciter's folder")
    name = parser.parse_args().reciter
    clip = Reciter(name).settings["basmala"]
    with ProcessPoolExecutor(6) as pool:
        pages = list(pool.map(partial(page_level, name), PAGES))
        openings = list(pool.map(partial(opening, name), SURAHS))
        edges = [0, *accumulate(map(len, pages))]
        level = np.concatenate(pages)

        sample = pages[clip["page"] - 1][clip["start_ms"] // STEP_MS : clip["end_ms"] // STEP_MS]
        basmalas = places(sample, level)
        starts = surah_starts(level, basmalas, len(sample), edges[:-1], openings)
        # In surah 1 it is a verse, and the surah starts with the first page
        unused = {place for place in basmalas if place > edges[1]} - set(starts)
        if unused or starts != sorted(set(starts)):
            raise SystemExit(f"The surahs don't fit the {len(basmalas)} basmalas: {starts}, unused: {unused}")

        jobs = []
        for surah, start, end in zip(SURAHS, starts, [*starts[1:], len(level)]):
            missing = start not in basmalas and surah not in SURAHS_WITHOUT_VERSE_0
            jobs.append((name, surah, middle_of_silence(level, start), middle_of_silence(level, end), missing))
        for job in pool.map(partial(write_surah, edges), jobs):
            print(job, flush=True)


def page_level(name: str, page: int) -> np.ndarray:
    """Return the loudness of every whole step of a page."""
    samples = decode(Reciter(name).page(page))
    step = STEP_MS * SAMPLES_PER_MS
    return loudness(np.pad(samples[: len(samples) // step * step], (0, step)))


def second_copy(name: str, surah: int) -> Path:
    reciter = Reciter(name)
    return fetch(reciter.settings["surahs_url"].format(surah=surah), reciter.build / "surahs" / f"{surah:03d}.mp3")


def opening(name: str, surah: int) -> tuple[np.ndarray, int]:
    """Return the loudness of the first words after the basmala, and the length of the surah with them."""
    samples = decode(second_copy(name, surah))
    phrases = find_phrases(samples, {0: 0}, Reciter(name).settings)
    words = phrases[0 if surah == 9 else 1]
    level = loudness(samples)
    start, end = words.start_ms // STEP_MS, min(words.end_ms, words.start_ms + FIRST_WORDS_MS) // STEP_MS
    return level[start:end], len(level) - start


def surah_starts(
    level: np.ndarray, basmalas: list[int], clip_steps: int, page_starts: list[int], openings: list[tuple[np.ndarray, int]]
) -> list[int]:
    starts = []
    expected = 0
    for surah, (words, steps) in zip(SURAHS, openings):
        found = []
        # His voice follows a basmala after a pause, and starts soon after the beginning of a page
        for place, voice in [(place, place + clip_steps) for place in basmalas] + [(place, place) for place in page_starts]:
            if abs(voice - expected) < SEARCH_MS // STEP_MS:
                part = level[voice : voice + 300 + len(words)]
                if len(part) >= len(words):
                    likenesses = likeness(words, part)
                    found.append((float(likenesses.max()), place, voice + int(likenesses.argmax())))
        best, place, voice = max(found)
        others = [other for other, elsewhere, _ in found if elsewhere != place]
        print(f"Surah {surah}: {best:.2f}, elsewhere {max(others, default=0):.2f}", flush=True)
        starts.append(place)
        expected = voice + steps
    return starts


def places(sample: np.ndarray, level: np.ndarray) -> list[int]:
    """Return everywhere this clip is in the recording."""
    likenesses = likeness(sample, level)
    found = []
    while likenesses.max() > SAME_CLIP:
        place = int(likenesses.argmax())
        found.append(place)
        likenesses[max(0, place - len(sample)) : place + len(sample)] = 0
    return sorted(found)


def likeness(sample: np.ndarray, level: np.ndarray) -> np.ndarray:
    """Return for every place in the sound how much it is like the sample."""
    sample, level = (np.maximum(part, np.percentile(part, 90) - 25) for part in (sample, level))  # the noise differs
    size = len(sample)
    centered = sample - sample.mean()
    sums, squares = (np.cumsum(np.concatenate([[0], part])) for part in (level, level**2))
    spread = squares[size:] - squares[:-size] - (sums[size:] - sums[:-size]) ** 2 / size
    return np.correlate(level, centered, "valid") / np.sqrt(np.maximum(spread, 1) * (centered**2).sum())


def middle_of_silence(level: np.ndarray, place: int) -> int:
    """Return the middle of the silence before this place."""
    quiet = np.percentile(level[max(0, place - 1000) : place + 1000], 90) - 20
    start = place
    while start > 0 and level[start - 1] < quiet:
        start -= 1
    return (start + place) // 2


def write_surah(edges: list[int], job: tuple[str, int, int, int, bool]) -> tuple[str, int, int, int, bool]:
    name, surah, start, end, needs_basmala = job
    reciter = Reciter(name)
    parts = []
    if needs_basmala:
        clip = reciter.settings["basmala"]
        around = slice(*((clip[key] + ms) * SOUND_SAMPLES_PER_MS for key, ms in (("start_ms", -300), ("end_ms", 300))))
        silence = np.zeros((PAUSE_MS - 300) * SOUND_SAMPLES_PER_MS, dtype=np.int16)
        parts += [silence, decode(reciter.page(clip["page"]), SOUND_SAMPLES_PER_MS)[around], silence]
    step = STEP_MS * SOUND_SAMPLES_PER_MS
    for index in range(bisect_right(edges, start) - 1, len(edges) - 1):
        if edges[index] >= end:
            break
        page = decode(reciter.page(PAGES[index]), SOUND_SAMPLES_PER_MS)[: (edges[index + 1] - edges[index]) * step]
        parts.append(page[max(0, start - edges[index]) * step : (end - edges[index]) * step])
        for gap in reciter.settings.get("missing_from_pages", []):
            if gap["surah"] == surah and gap["after_page"] == PAGES[index]:
                sound = decode(second_copy(name, surah), SOUND_SAMPLES_PER_MS)
                parts.append(sound[gap["start_ms"] * SOUND_SAMPLES_PER_MS : gap["end_ms"] * SOUND_SAMPLES_PER_MS])
    write_sound(reciter.audio_file(surah), np.concatenate(parts))
    return job


def write_sound(file: Path, samples: np.ndarray) -> None:
    file.parent.mkdir(parents=True, exist_ok=True)
    partial_file = file.with_name(f"{file.stem}.part{file.suffix}")
    command = [FFMPEG, "-v", "error", "-y", "-f", "s16le", "-ar", str(SOUND_SAMPLES_PER_MS * 1000), "-ac", "1", "-i", "-"]
    subprocess.run([*command, "-fflags", "+bitexact", partial_file], input=samples.tobytes(), check=True)
    partial_file.replace(file)


if __name__ == "__main__":
    main()
