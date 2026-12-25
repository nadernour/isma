"""Check the stops without listening to them: does every phrase end where a word ends, and in the right verse?
And does he recite every word?

A speech recognition model writes down what it hears in every phrase, and that is compared with the text of
the Quran. The phrases that don't fit go to build/RECITER/odd_phrases.txt. Look at each of them: the model
makes spelling mistakes, so most of them turn out to be fine.

Usage: python check_stops.py RECITER [SURAH ...]
The whole Quran takes a graphics card a few hours. What was heard is kept, so after a correction it only
listens to the phrases that changed.
"""

import argparse
import ctypes
import json
import os
import re
import site
from bisect import bisect_left
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from rapidfuzz.distance import Levenshtein

from recitation import FOLDER, SAMPLES_PER_MS, SURAHS, Phrase, Reciter, decode, fetch, sha256

TEXT_URL = "https://api.quran.com/api/v4/quran/verses/imlaei?chapter_number={surah}"
BASMALA = "بسم الله الرحمن الرحيم"

# Letters that open a surah are recited by their names
LETTER_NAMES = {
    "الم": "الف لام ميم", "المص": "الف لام ميم صاد", "الر": "الف لام را", "المر": "الف لام ميم را",
    "كهيعص": "كاف ها يا عين صاد", "طه": "طا ها", "طسم": "طا سين ميم", "طس": "طا سين", "يس": "يا سين",
    "ص": "صاد", "حم": "حا ميم", "عسق": "عين سين قاف", "ق": "قاف", "ن": "نون",
}  # fmt: skip

LEAD_MS = 150
TAIL_MS = 250
DIFFERENT_LETTERS = 16  # so many letters in a row that hardly fit are missing words
LONGEST_CLIP_MS = 29_950  # the model listens to 30 seconds at most, so longer phrases are cut into parts


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("reciter", help="the name of the reciter's folder")
    parser.add_argument("surahs", type=int, nargs="*", default=SURAHS)
    args = parser.parse_args()

    reciter = Reciter(args.reciter)
    model = None
    for surah in args.surahs:
        phrases = reciter.read_stops(surah)
        heard = read_heard(reciter, surah)
        new = [phrase for phrase in phrases if key(phrase) not in heard]
        if new:
            model = model or load_model()
            heard |= listen(model, decode(reciter.audio(surah)), new)
            write_heard(reciter, surah, heard)
            print(f"Surah {surah}: listened to {len(new)} phrases", flush=True)

    with ProcessPoolExecutor(min(8, os.cpu_count())) as pool:
        odd = list(pool.map(find_odd_phrases, [args.reciter] * len(args.surahs), args.surahs))
    report = reciter.build / "odd_phrases.txt"
    report.write_text("\n".join(text for texts in odd for text in texts), encoding="utf-8")
    print(f"{sum(map(len, odd))} phrases to look at, in {report}")


def key(phrase: Phrase) -> str:
    return f"{phrase.start_ms}-{phrase.end_ms}"


def heard_file(reciter: Reciter, surah: int) -> Path:
    return reciter.build / "heard" / f"{surah:03d}.json"


def read_heard(reciter: Reciter, surah: int) -> dict[str, str]:
    """Return what the model heard before, by the times of the phrase."""
    file = heard_file(reciter, surah)
    if not file.exists():
        return {}
    saved = json.loads(file.read_text(encoding="utf-8"))
    return saved["heard"] if saved["audio_sha256"] == sha256(reciter.audio(surah)) else {}


def write_heard(reciter: Reciter, surah: int, heard: dict[str, str]) -> None:
    file = heard_file(reciter, surah)
    file.parent.mkdir(parents=True, exist_ok=True)
    saved = {"audio_sha256": sha256(reciter.audio(surah)), "heard": heard}
    file.write_text(json.dumps(saved, ensure_ascii=False, indent=1), encoding="utf-8")


def load_model():
    load_nvidia_libraries()
    from faster_whisper import BatchedInferencePipeline, WhisperModel

    return BatchedInferencePipeline(WhisperModel("turbo"))


def load_nvidia_libraries() -> None:
    """Make NVIDIA's libraries usable. The system doesn't look for them among the Python packages by itself."""
    for packages in map(Path, site.getsitepackages()):
        if os.name == "nt":
            for folder in packages.glob("nvidia/*/bin"):
                os.add_dll_directory(str(folder))
                os.environ["PATH"] = f"{folder}{os.pathsep}{os.environ['PATH']}"
        else:
            # They need each other, so the ones that others need come first
            for name in ("cublas/lib/libcublasLt.so.*", "cublas/lib/libcublas.so.*", "cudnn/lib/libcudnn*.so.*"):
                for library in sorted(packages.glob(f"nvidia/{name}")):
                    ctypes.CDLL(str(library), mode=ctypes.RTLD_GLOBAL)


def listen(model, samples: np.ndarray, phrases: list[Phrase]) -> dict[str, str]:
    duration_ms = len(samples) // SAMPLES_PER_MS
    clips = []
    phrase_of_clip = []
    for index, phrase in enumerate(phrases):
        start_ms = max(0, phrase.start_ms - LEAD_MS)
        end_ms = min(duration_ms, phrase.end_ms + TAIL_MS)
        parts = (end_ms - start_ms) // LONGEST_CLIP_MS + 1
        edges = np.linspace(start_ms, end_ms, parts + 1) / 1000
        clips += [{"start": float(start), "end": float(end)} for start, end in zip(edges, edges[1:])]
        phrase_of_clip += [index] * parts
    # The model takes the length of the sound for the limit of all clips together, with a gap for each
    sound = np.pad(samples.astype(np.float32) / 32768, (0, (len(clips) + 4) * 500 * SAMPLES_PER_MS))
    segments, _ = model.transcribe(
        sound, language="ar", beam_size=5, temperature=0, condition_on_previous_text=False,
        vad_filter=False, clip_timestamps=clips, batch_size=16,
    )  # fmt: skip
    texts = [""] * len(phrases)
    for segment in segments:
        nearest = min(range(len(clips)), key=lambda index: abs(clips[index]["start"] - segment.start))
        texts[phrase_of_clip[nearest]] += f" {segment.text}"
    return {key(phrase): text.strip() for phrase, text in zip(phrases, texts)}


def find_odd_phrases(reciter_name: str, surah: int) -> list[str]:
    reciter = Reciter(reciter_name)
    phrases = reciter.read_stops(surah)
    saved = read_heard(reciter, surah)
    heard = [simplify(saved[key(phrase)]).replace(" ", "") for phrase in phrases]
    words = read_words(surah, with_basmala=phrases[0].first_verse == 0)

    # Where every word ends, counted in letters from the start of the surah
    word_ends = np.cumsum([len(word) for _, word in words]).tolist()
    text = "".join(word for _, word in words)
    in_text = align("".join(heard), text)

    odd = []
    for start, end in find_missing_parts("".join(heard), text):
        verses = sorted({words[min(bisect_left(word_ends, letter + 1), len(words) - 1)][0] for letter in (start, end - 1)})
        odd.append(f"Surah {surah}, verse {verses}: nobody recites this\n  text:  {text[start:end]}\n")
    letters = 0
    for index, phrase in enumerate(phrases):
        letters += len(heard[index])
        end = in_text[letters] if index < len(phrases) - 1 else len(text)
        after = min(bisect_left(word_ends, end), len(word_ends) - 1)
        last = min((max(after - 1, 0), after), key=lambda word: abs(word_ends[word] - end))
        problems = []
        if not heard[index]:
            problems.append("nothing was heard")
        else:
            distance = abs(word_ends[last] - end)
            if distance > 1:
                problems.append(f"it ends {distance} letters from the end of a word")
            if words[last][0] != phrase.last_verse:
                problems.append(f"its last word is in verse {words[last][0]}")
        if problems:
            before = " ".join(word for _, word in words[max(0, last - 3) : last + 1])
            following = " ".join(word for _, word in words[last + 1 : last + 4])
            odd.append(
                f"Surah {surah}, phrase {index}, verse {phrase.last_verse}, "
                f"{phrase.start_ms} to {phrase.end_ms} ms: {', '.join(problems)}\n"
                f"  heard: {saved[key(phrase)]}\n  text:  {before} | {following}\n"
            )
    return odd


def read_words(surah: int, with_basmala: bool) -> list[tuple[int, str]]:
    """Return the words of the surah, each with its verse."""
    file = fetch(TEXT_URL.format(surah=surah), FOLDER / "build" / "text" / f"{surah:03d}.json")
    words = [(0, word) for word in BASMALA.split()] if with_basmala else []
    for verse, content in enumerate(json.loads(file.read_text(encoding="utf-8"))["verses"], start=1):
        verse_words = simplify(content["text_imlaei"]).split()
        if verse <= 2 and verse_words[0] in LETTER_NAMES:
            verse_words[:1] = LETTER_NAMES[verse_words[0]].split()
        words += [(verse, word) for word in verse_words]
    return words


def simplify(text: str) -> str:
    """Remove the vowel signs, and write letters that are easily confused in the same way."""
    text = re.sub("[\u0610-\u061a\u064b-\u065f\u0670\u06d6-\u06ed\u0640\u0621]", "", text)
    text = re.sub("[\u0622\u0623\u0625\u0671]", "\u0627", text)
    text = text.translate(str.maketrans("ىةؤئ", "يهوي"))
    return re.sub("[^\u0621-\u064a ]", "", text)


def find_missing_parts(heard: str, text: str) -> list[tuple[int, int]]:
    """Return where hardly any letter of the text was heard for a while. A few always fit by chance.

    What he says twice is no problem: after a stop, reciters go back a few words to connect the meaning.
    """
    fits = np.zeros(len(text))
    for block in Levenshtein.opcodes(heard, text):
        if block.tag == "equal":
            fits[block.dest_start : block.dest_end] = 1
    parts: list[tuple[int, int]] = []
    size = DIFFERENT_LETTERS
    if len(fits) < size:
        return parts
    for start in np.flatnonzero(np.convolve(fits, np.ones(size), "valid") <= size // 4).tolist():
        if parts and start <= parts[-1][1]:
            parts[-1] = (parts[-1][0], start + size)
        else:
            parts.append((start, start + size))
    return parts


def align(heard: str, text: str) -> list[int]:
    """Return for every number of heard letters how many letters of the text they stand for."""
    in_text = [0] * (len(heard) + 1)
    for part in Levenshtein.opcodes(heard, text):
        for position in range(part.src_start, part.src_end + 1):
            in_text[position] = part.dest_start + min(position - part.src_start, part.dest_end - part.dest_start)
        in_text[part.src_end] = part.dest_end
    return in_text


if __name__ == "__main__":
    main()
