"""Moves the stops so that no first or last letter is left out.

    python tools/keep_letters.py RECITER [SURAH ...]

The sheikh holds some letters for a moment, and what he says before or after that is short: the end
of "al-Haqq", "khusr" and "hajj", or the "wa" of "wattaqu" and the "bi" of "bismillah". For
find_stops.py that moment can look like a stop. This finds such a sound close to every phrase: it has
a pitch like a voice, unlike a breath, and is clearly louder than the room.

It needs the words of the phrases from map_words.py, and changes the files in RECITER/stops.
"""

import argparse
import os
import re
from concurrent.futures import ProcessPoolExecutor
from dataclasses import dataclass, replace

import numpy as np
from map_words import read_verses, words_folder
from recitation import SAMPLES_PER_MS, SURAHS, Phrase, Reciter, decode

STEP_MS = 10
PIECE_MS = 40  # long enough to hear the pitch of a voice
PITCH_HZ = (70, 400)
VOICED = 0.65  # how regular a voice is, where 1 is a perfect tone
LOUDER_DB = 7  # than the room

LAST_LETTER_MS = 950  # so late can his last letter be when he holds the one before it
FIRST_LETTER_MS = 520  # so early can the first letter end before the rest of the word
NEAR_MS = 350  # any other sound belongs to the word only if it is so close
ALREADY_HEARD_MS = 150  # cut_sound.py keeps so much around a phrase anyway
CLOSEST_MS = 90  # so close can two phrases come
BOUNCING_LETTERS = "قطبجد"
BASMALA_END = "ٱلرَّحِيمِ"


@dataclass(frozen=True)
class Sound:
    start_ms: int
    loudest_ms: int
    end_ms: int
    level_db: int  # compared with the loud parts of the phrase
    voiced: float


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("reciter", help="the name of the reciter's folder")
    parser.add_argument("surahs", type=int, nargs="*")
    args = parser.parse_args()
    surahs = args.surahs or SURAHS
    with ProcessPoolExecutor(min(6, os.cpu_count())) as pool:
        moves = [move for moved in pool.map(keep_letters, [args.reciter] * len(surahs), surahs) for move in moved]
    print("\n".join(moves))
    earlier = sum("starts" in move for move in moves)
    print(f"{earlier} phrases start earlier, and {len(moves) - earlier} end later")


def keep_letters(reciter_name: str, surah: int) -> list[str]:
    reciter = Reciter(reciter_name)
    phrases = reciter.read_stops(surah)
    samples = decode(reciter.audio(surah)).astype(float)
    words = last_words(reciter_name, surah)
    moves = []
    kept = list(phrases)
    for index, phrase in enumerate(phrases):
        voice = np.abs(samples[phrase.start_ms * SAMPLES_PER_MS : phrase.end_ms * SAMPLES_PER_MS])
        loud = np.percentile(voice, 95) + 1
        previous_end = phrases[index - 1].end_ms if index else 0
        next_start = phrases[index + 1].start_ms if index + 1 < len(phrases) else len(samples) // SAMPLES_PER_MS

        start = first_letter(samples, loud, previous_end, phrase.start_ms)
        end = last_letter(samples, loud, phrase.end_ms, next_start, words[index])
        if index and start - kept[index - 1].end_ms < CLOSEST_MS:
            start = phrase.start_ms  # the sound was the end of the phrase before
        if start < phrase.start_ms:
            moves.append(f"{surah}:{phrase.first_verse} starts {phrase.start_ms - start} ms earlier")
        if end > phrase.end_ms:
            moves.append(f"{surah}:{phrase.last_verse} ends {end - phrase.end_ms} ms later")
        kept[index] = replace(phrase, start_ms=start, end_ms=end)
    if kept != phrases:
        reciter.write_stops(surah, kept)
    return moves


def last_words(reciter_name: str, surah: int) -> list[str]:
    verses = read_verses(surah)
    lines = (words_folder(reciter_name) / f"{surah:03d}.txt").read_text(encoding="utf-8").splitlines()
    places = [line.split()[2:] for line in lines]
    return [verses[int(verse) - 1][int(word)] if verse != "0" else BASMALA_END for verse, word in places]


def ends_with_held_letter(word: str) -> bool:
    """Whether the last letter bounces, or follows a letter without a vowel."""
    if letters_of(word)[-1:] in tuple(BOUNCING_LETTERS):
        return True
    without_marks = re.sub("[\u06d6-\u06ed\u00a0 ]+$", "", word)
    return re.search("\u0652[\u0621-\u064a][\u064b-\u0652]*$", without_marks) is not None


def letters_of(word: str) -> str:
    return re.sub("[^\u0621-\u064a\u0671]", "", word)


def last_letter(samples: np.ndarray, loud: float, end: int, next_start: int, word: str) -> int:
    """Return where the phrase ends together with a short sound after it."""
    pieces = measure(samples, loud, end - 300, min(next_start, end + 1300))
    room = np.median([level for time, level, _ in pieces if time >= end] or [0])
    holds_letter = ends_with_held_letter(word)
    is_breathed = letters_of(word)[-1:] in ("ك", "ت")  # they end without a pitch
    for sound in rising_sounds(pieces):
        late = sound.loudest_ms - end
        belongs = late <= NEAR_MS and sound.level_db > -21 or holds_letter and late <= LAST_LETTER_MS
        is_voice = sound.voiced >= VOICED or is_breathed and late <= NEAR_MS
        is_letter = is_voice and sound.level_db > -23 and sound.level_db >= room + LOUDER_DB
        is_closer_to_next = next_start - sound.end_ms < sound.start_ms - end
        if late >= ALREADY_HEARD_MS and belongs and is_letter and not is_closer_to_next:
            end = max(end, min(sound.end_ms, next_start - 100))
    return end


def first_letter(samples: np.ndarray, loud: float, previous_end: int, start: int) -> int:
    """Return where the phrase starts together with a short sound before it."""
    pieces = measure(samples, loud, max(previous_end + 100, start - 900), start - 50)
    if len(pieces) < 8:
        return start
    room = np.median([level for _, level, _ in pieces])
    quiet = max(-24, min(room + LOUDER_DB, -14))
    first = start
    for sound in reversed(loud_sounds(pieces, quiet)):
        is_close = start - sound.end_ms <= ALREADY_HEARD_MS and sound.level_db > -21
        is_voice = sound.voiced >= (0.35 if is_close or sound.level_db > -8 else 0.75)
        is_letter = is_voice and sound.end_ms - sound.start_ms >= PIECE_MS + 2 * STEP_MS
        is_closer_to_previous = sound.start_ms - previous_end < start - sound.end_ms
        if start - sound.end_ms < FIRST_LETTER_MS and is_letter and not is_closer_to_previous:
            first = sound.start_ms
    return first if start - first >= 110 else start


def measure(samples: np.ndarray, loud: float, start: int, end: int) -> list[tuple[int, int, float]]:
    """Return the time, how loud it is in dB, and how much it sounds like a voice."""
    pieces = []
    for time in range(max(start, 0), end - PIECE_MS, STEP_MS):
        piece = samples[time * SAMPLES_PER_MS : (time + PIECE_MS) * SAMPLES_PER_MS]
        level = round(20 * np.log10(np.abs(piece).max() / loud + 1e-4))
        pieces.append((time, level, voicedness(piece)))
    return pieces


def voicedness(piece: np.ndarray) -> float:
    """Compare the piece with itself a moment later. A voice repeats, and a breath doesn't."""
    piece = piece - piece.mean()
    if not piece.any():
        return 0
    shortest, longest = (SAMPLES_PER_MS * 1000 // hz for hz in reversed(PITCH_HZ))
    spectrum = np.fft.rfft(piece, 2048)
    likeness = np.fft.irfft(spectrum * np.conj(spectrum))[: longest + 1]
    likeness *= len(piece) / (len(piece) - np.arange(len(likeness)))  # less of the piece is left to compare
    return float(likeness[shortest:].max() / likeness[0])


def rising_sounds(pieces: list[tuple[int, int, float]]) -> list[Sound]:
    """Return the sounds that begin after a quieter moment. The echo of his voice only gets quieter."""
    levels = [level for _, level, _ in pieces]
    sounds = []
    index = 1
    while index < len(pieces):
        quiet = min(levels[max(0, index - 30) : index])
        last = index
        if quiet <= -13 and levels[index] >= quiet + 5 and levels[index] > -33:
            while last + 1 < len(pieces) and levels[last + 1] > max(quiet + 3, max(levels[index : last + 1]) - 9):
                last += 1
            sounds.append(sound_of(pieces[index : last + 1]))
        index = last + 1
    return sounds


def loud_sounds(pieces: list[tuple[int, int, float]], quiet: float) -> list[Sound]:
    sounds = []
    current = []
    for piece in [*pieces, (0, -100, 0)]:
        if piece[1] > quiet:
            current.append(piece)
        elif current:
            sounds.append(sound_of(current))
            current = []
    return sounds


def sound_of(pieces: list[tuple[int, int, float]]) -> Sound:
    loudest_ms, level, _ = max(pieces, key=lambda piece: piece[1])
    return Sound(pieces[0][0], loudest_ms, pieces[-1][0] + PIECE_MS, level, max(piece[2] for piece in pieces))


if __name__ == "__main__":
    main()
