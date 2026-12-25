"""Find out when every verse starts in a recording that nobody has published the verse times of.

It cuts the recording at every stop, lets a speech recognition model write down each part, and compares that with
the text of the Quran. A verse that starts after a stop gets the time of that stop. Where he joins two verses, the
time is an estimate. The result is written next to the recording in the build folder, where find_stops.py reads it.

Usage: python find_verse_times.py RECITER [SURAH ...]
Without surahs it does those that have no times yet. It also names the surahs that he opens with "a'udhu billah",
which belong into surahs_with_opening in reciter.json.
"""

import argparse
import json
from bisect import bisect_left
from itertools import accumulate

from check_stops import align, key, listen, load_model, read_heard, read_words, simplify, write_heard
from find_stops import SURAHS_WITHOUT_VERSE_0, find_phrases
from recitation import SURAHS, Phrase, Reciter, decode

SAME_PLACE_LETTERS = 4  # how far from a stop a verse can seem to start, because of words that were misheard
OPENING = "اعوذ"


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("reciter", help="the name of the reciter's folder")
    parser.add_argument("surahs", type=int, nargs="*")
    args = parser.parse_args()

    reciter = Reciter(args.reciter)
    surahs = args.surahs or [surah for surah in SURAHS if not reciter.verse_times_file(surah).exists()]
    # Every short pause may be the end of a verse
    settings = reciter.settings | {"shortest_stop_ms": reciter.settings["shortest_stop_after_verse_ms"]}
    model = None
    openings = []
    for surah in surahs:
        samples = decode(reciter.audio(surah))
        first_verse = 1 if surah in SURAHS_WITHOUT_VERSE_0 else 0
        phrases = find_phrases(samples, {first_verse: 0}, settings)
        heard = read_heard(reciter, surah)
        new = [phrase for phrase in phrases if key(phrase) not in heard]
        if new:
            model = model or load_model()
            heard |= listen(model, samples, new)
            write_heard(reciter, surah, heard)
        texts = [simplify(heard[key(phrase)]).replace(" ", "") for phrase in phrases]
        if OPENING in texts[0][:8]:
            openings.append(surah)
        starts, joined = find_verse_starts(phrases, texts, read_words(surah, with_basmala=first_verse == 0))
        ends = [*list(starts.values())[1:], phrases[-1].end_ms]
        times = [
            {"ayah": verse, "start_time": start, "end_time": end}
            for (verse, start), end in zip(starts.items(), ends)
        ]
        reciter.verse_times_file(surah).write_text(json.dumps(times), encoding="utf-8")
        print(f"Surah {surah}: {len(starts)} verses, estimated: {joined or 'none'}", flush=True)
    print(f"Surahs with an opening: {openings}")


def find_verse_starts(
    phrases: list[Phrase], heard: list[str], words: list[tuple[int, str]]
) -> tuple[dict[int, int], list[int]]:
    """Return when every verse starts, in ms, and the verses for which that is only an estimate."""
    text = "".join(word for _, word in words)
    in_text = align("".join(heard), text)
    phrase_starts = [0, *accumulate(map(len, heard))]  # counted in heard letters
    stops = [in_text[letters] for letters in phrase_starts[:-1]]

    starts: dict[int, int] = {}
    joined = []
    letters = 0
    nearest = -1
    for verse, word in words:
        if verse not in starts:
            later = range(nearest + 1, len(stops))  # two verses can't start after the same stop
            closest = min(later, key=lambda index: abs(stops[index] - letters), default=0)
            if abs(stops[closest] - letters) <= SAME_PLACE_LETTERS or not starts:
                nearest = closest
                starts[verse] = phrases[nearest].start_ms
            else:
                position = bisect_left(in_text, letters)
                index = max(bisect_left(phrase_starts, position) - 1, 0)
                part = (position - phrase_starts[index]) / max(len(heard[index]), 1)
                phrase = phrases[index]
                starts[verse] = round(phrase.start_ms + part * (phrase.end_ms - phrase.start_ms))
                joined.append(verse)
        letters += len(word)
    return starts, joined


if __name__ == "__main__":
    main()
