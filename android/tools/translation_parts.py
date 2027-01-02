"""Helps to match a translation to what the reciters recite, for its list in assets/quran.

    python3 tools/translation_parts.py sheets LANGUAGE      worksheets for the places that the list doesn't have yet
    python3 tools/translation_parts.py check FOLDER         what is missing or wrong in the answers in one folder
    python3 tools/translation_parts.py compare LANGUAGE     where the two answers to a worksheet differ
    python3 tools/translation_parts.py merge LANGUAGE       puts the answers into the list, if none of them differ
    python3 tools/translation_parts.py negations LANGUAGE   parts of the list that may have lost their "not"

LANGUAGE is how the files of the translation are called, such as "indonesian". The worksheets are in
build/matching/LANGUAGE, twice each, so that two people or agents can match them separately: 1a and 1b, 2a and 2b.
The README says how to use all of this, under "Adding a translation". Needs Python 3.10 or newer.
"""

import argparse
import re
import sys
from collections import defaultdict
from pathlib import Path

ANDROID = Path(__file__).resolve().parents[1]
ASSETS = ANDROID / "app/src/main/assets"
TASK = Path(__file__).with_name("matching_task.md")
SHEETS = ANDROID / "build/matching"
PLACES_IN_SHEET = 750
WORDS_IN_BASMALA = 4
NO_SPLIT = "-"

# The words for "not" in each translation, as regular expressions. A new language needs its own
NEGATIONS = {
    "english": r"\b(not|no|nor|never|neither|none|nothing|without|cannot|unable)\b|n't",
    "indonesian": r"\b(tidak|bukan|jangan|tiada|belum|tanpa|tak)",
}
ARABIC_NEGATION = re.compile("[وفأ]*(لا|ألا|لئلا|لم|لن|ليس|ليست|ليسوا|لست|لستم|لستن)")
ARABIC_MARKS = re.compile("[\u0640\u064B-\u065F\u0670\u06D6-\u06ED]")

# These two are the same as in QuranText.kt and Translation.kt
SPACE_BEFORE_MARK = re.compile(" (?=[\u06D6-\u06ED])")
NOTE_MARK = re.compile(r" \[\d+( b)?](?![^\W\d_]|\()|\[\d+( b)?]")

Verse = tuple[int, int]
Place = tuple[int, int, int]  # The surah, the verse, and the word after the place
Answers = dict[Place, list[str]]  # The first words, or NO_SPLIT and the reason


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True, metavar="COMMAND")
    commands.add_parser("check").add_argument("folder", type=Path)
    for command in ["sheets", "compare", "merge", "negations"]:
        commands.add_parser(command).add_argument("language")
    args = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")

    match args.command:
        case "sheets":
            write_sheets(args.language)
        case "check":
            problems = check(args.folder)
            print(*problems, f"{len(problems)} problems", sep="\n")
        case "compare":
            print(f"{compare(args.language)} places differ")
        case "merge":
            merge(args.language)
        case "negations":
            show_lost_negations(args.language)


def write_sheets(language: str) -> None:
    folder = SHEETS / language
    if folder.exists():
        sys.exit(f"{folder} exists already. Remove it if you don't need its answers any more")
    arabic, translation = read_arabic(), read_translation(language)
    listed = read_answers(list_path(language))
    places = places_by_verse(arabic)
    # The whole verse, also if only one place is new, because its parts depend on each other
    missing = {verse: words for verse, words in places.items() if any((*verse, word) not in listed for word in words)}
    sheet, size, number = [], 0, 0
    for verse, words in missing.items():
        sheet.append(sheet_of_verse(verse, words, arabic[verse], translation[verse]))
        size += len(words)
        if size >= PLACES_IN_SHEET or verse == list(missing)[-1]:
            number += 1
            for copy in "ab":
                target = folder / f"{number}{copy}"
                target.mkdir(parents=True)
                (target / "worksheet.txt").write_text("\n".join(sheet), encoding="utf-8", newline="\n")
                task = TASK.read_text(encoding="utf-8").replace("SCRIPT", str(Path(__file__).resolve()))
                (target / "task.md").write_text(task, encoding="utf-8", newline="\n")
            print(f"{folder / str(number)}a and b: {size} places")
            sheet, size = [], 0
    if not missing:
        print("The list has every place")


def sheet_of_verse(verse: Verse, words: list[int], arabic: list[str], translation: str) -> str:
    lines = [f"## {verse[0]}:{verse[1]}", f"TEXT: {translation}"]
    starts = [0, *words]
    for start, end in zip(starts, [*words, len(arabic)]):
        name = f"{verse[0]}|{verse[1]}|{start}|" if start else "start"
        lines.append(f"{name}  {' '.join(arabic[start:end])}")
    return "\n".join(lines) + "\n"


def read_sheet(folder: Path) -> tuple[dict[Verse, str], dict[Place, str]]:
    """The translation of every verse of a worksheet, and the Arabic before and after every place."""
    translation, places, before = {}, {}, ""
    for line in (folder / "worksheet.txt").read_text(encoding="utf-8").splitlines():
        if line.startswith("## "):
            surah, verse = map(int, line[3:].split(":"))
        elif line.startswith("TEXT: "):
            translation[surah, verse] = line.removeprefix("TEXT: ")
        elif line.startswith("start"):
            before = line.removeprefix("start").strip()
        elif line:
            *_, word, arabic = line.split("|")
            places[surah, verse, int(word)] = f"{before}  ||  {arabic.strip()}"
            before = arabic.strip()
    return translation, places


def check(folder: Path) -> list[str]:
    translation, places = read_sheet(folder)
    answers = read_answers(folder / "answers.txt")
    problems = [f"Missing: {name(place)}" for place in places if place not in answers]
    problems += [f"Not in the worksheet: {name(place)}" for place in answers if place not in places]
    if list(answers) != sorted(answers):
        problems.append("The places are not in order")
    for place, answer in answers.items():
        if (answer[0] == NO_SPLIT) != (len(answer) == 2) or not all(answer):
            problems.append(f"Needs the first words, or {NO_SPLIT} and a reason: {name(place)}{'|'.join(answer)}")
    answers = {place: answer for place, answer in answers.items() if place in places}
    for place, start in starts(answers, translation).items():
        words = answers[place][0]
        if start == -1 or f" {words}" in translation[place[:2]][start:]:
            problems.append(f"Not after the part before it, or more than once: {name(place)}{words}")
    return problems


def compare(language: str) -> int:
    """Shows the differences by where the split is, because the same split can be written with more or fewer words."""
    different = 0
    for first, second in sheet_pairs(language):
        translation, places = read_sheet(first)
        both = []
        for folder in (first, second):
            if check(folder):
                sys.exit(f"{folder} has problems. Run check on it")
            both.append(starts(read_answers(folder / "answers.txt"), translation))
        for place, arabic in places.items():
            if both[0].get(place) != both[1].get(place):
                different += 1
                print(f"{name(place)}  {arabic}")
                for folder, split in zip((first, second), both):
                    text = translation[place[:2]]
                    start = split.get(place)
                    shown = "not split" if start is None else f"{text[:start]}|| {text[start:]}"
                    print(f"  {folder.name}: {shown}")
                print()
    return different


def merge(language: str) -> None:
    if compare(language):
        sys.exit("Settle these first: correct the answer that is wrong, in its folder")
    path = list_path(language)
    header = [line for line in path.read_text(encoding="utf-8").splitlines() if line.startswith("#")]
    answers = read_answers(path)
    for first, _ in sheet_pairs(language):
        answers |= read_answers(first / "answers.txt")
    lines = [name(place) + "|".join(answer) for place, answer in sorted(answers.items())]
    path.write_text("\n".join([*header, *lines]) + "\n", encoding="utf-8", newline="\n")
    print(f"{path} has {len(answers)} places now")


def show_lost_negations(language: str) -> None:
    if language not in NEGATIONS:
        sys.exit(f'Write the words for "not" of this language in NEGATIONS, in {Path(__file__).name}')
    negation = re.compile(NEGATIONS[language], re.IGNORECASE)
    arabic, translation = read_arabic(), read_translation(language)
    parts = defaultdict(list)
    for place, start in starts(read_answers(list_path(language)), translation).items():
        parts[place[:2]].append((place[2], start))
    for verse, splits in parts.items():
        ends = [*splits[1:], (len(arabic[verse]), len(translation[verse]))]
        for (word, start), (last_word, end) in zip(splits, ends):
            words, text = arabic[verse][word:last_word], translation[verse][start:end]
            if any(map(is_negation, words[:2])) and not negation.search(text):
                print(f"{name((*verse, word))}  {' '.join(words)}\n  {text}\n")


def is_negation(word: str) -> bool:
    # Without their marks, "why" looks the same as "did not", and "surely" the same as "that not"
    if "لِمَ" in word or "أَلَا" in word:
        return False
    return ARABIC_NEGATION.fullmatch(ARABIC_MARKS.sub("", word).strip("\u00A0")) is not None


def starts(answers: Answers, translation: dict[Verse, str]) -> dict[Place, int]:
    """Where the parts start in the translation, or -1 if the words aren't after the part before."""
    found, last = {}, defaultdict(int)
    for place, (words, *_) in answers.items():
        if words != NO_SPLIT:
            verse = place[:2]
            found[place] = start = translation[verse].find(f" {words}", last[verse]) + 1 or -1
            last[verse] = max(last[verse], start)
    return found


def places_by_verse(arabic: dict[Verse, list[str]]) -> dict[Verse, list[int]]:
    """The words inside each verse before which a reciter stops or starts."""
    places = defaultdict(set)
    for path in (ASSETS / "words").glob("*.txt"):
        for line in path.read_text(encoding="utf-8").splitlines():
            surah, words = line.split("|")
            first_verse, first_word, last_verse, last_word = map(int, words.split())
            places[int(surah), first_verse].add(first_word)
            places[int(surah), last_verse].add(last_word + 1)
    inside = {verse: sorted(places[verse] & set(range(1, len(arabic[verse])))) for verse in sorted(places)}
    return {verse: words for verse, words in inside.items() if words}


def read_arabic() -> dict[Verse, list[str]]:
    """The words of every verse. The basmala before a surah is its verse 0, as in QuranText.kt."""
    verses = {}
    for (surah, verse), text in read_lines(ASSETS / "quran/arabic.txt"):
        words = SPACE_BEFORE_MARK.sub("\u00A0", text).split(" ")
        if verse == 1 and surah not in (1, 9):
            verses[surah, 0] = words[:WORDS_IN_BASMALA]
            words = words[WORDS_IN_BASMALA:]
        verses[surah, verse] = words
    return verses


def read_translation(language: str) -> dict[Verse, str]:
    """The verses without their footnotes: only the first line of a verse is its text."""
    verses = {}
    for verse, text in read_lines(ASSETS / f"quran/{language}.txt"):
        verses.setdefault(verse, NOTE_MARK.sub("", text))
    return verses


def read_lines(path: Path) -> list[tuple[Verse, str]]:
    lines = [line.split("|", 2) for line in path.read_text(encoding="utf-8").split("\n") if line[:1].isdigit()]
    return [((int(surah), int(verse)), text) for surah, verse, text in lines]


def read_answers(path: Path) -> Answers:
    lines = path.read_text(encoding="utf-8").splitlines()
    parts = [line.split("|") for line in lines if line and not line.startswith("#")]
    return {(int(surah), int(verse), int(word)): answer for surah, verse, word, *answer in parts}


def sheet_pairs(language: str) -> list[tuple[Path, Path]]:
    firsts = sorted((SHEETS / language).glob("*a"), key=lambda folder: int(folder.name[:-1]))
    return [(first, first.with_name(first.name[:-1] + "b")) for first in firsts]


def list_path(language: str) -> Path:
    return ASSETS / f"quran/{language}-parts.txt"


def name(place: Place) -> str:
    return "|".join(map(str, place)) + "|"


if __name__ == "__main__":
    main()
