"""What the other tools share: the settings of a reciter, the recording, and the files with the stops."""

import hashlib
import json
import shutil
import subprocess
import urllib.request
from collections import Counter
from dataclasses import dataclass
from pathlib import Path

import imageio_ffmpeg
import numpy as np

FOLDER = Path(__file__).resolve().parents[1]
FFMPEG = imageio_ffmpeg.get_ffmpeg_exe()
SURAHS = range(1, 115)
SAMPLES_PER_MS = 16  # enough to find the stops and to recognize the words


@dataclass(frozen=True)
class Phrase:
    first_verse: int  # 0 is the basmala before verse 1
    last_verse: int  # the same verse, unless he joins verses without stopping
    start_ms: int
    end_ms: int


class Reciter:
    """A folder with reciter.json and the stops. What can be made again is in the build folder."""

    def __init__(self, name: str):
        self.folder = FOLDER / name
        self.build = FOLDER / "build" / name
        self.settings = json.loads((self.folder / "reciter.json").read_text(encoding="utf-8"))

    def audio(self, surah: int) -> Path:
        url = self.settings["audio_url"].format(surah=surah)
        return fetch(url, self.build / "sources" / f"{surah:03d}.mp3")

    def verse_times(self, surah: int) -> Path:
        url = self.settings["verse_times_url"].format(surah=surah)
        return fetch(url, self.build / "sources" / f"{surah:03d}.json")

    def stops_file(self, surah: int) -> Path:
        return self.folder / "stops" / f"{surah:03d}.json"

    def archive(self, surah: int) -> Path:
        return FOLDER / "build" / "releases" / self.settings["release"] / f"{surah:03d}.zip"

    def write_stops(self, surah: int, phrases: list[Phrase]) -> None:
        """Write one line for each phrase, so that a change is easy to see in git."""
        lines = ",\n".join(
            f'    {{"verses": [{phrase.first_verse}, {phrase.last_verse}], '
            f'"start_ms": {phrase.start_ms}, "end_ms": {phrase.end_ms}}}'
            for phrase in phrases
        )
        file = self.stops_file(surah)
        file.parent.mkdir(exist_ok=True)
        text = f'{{\n  "audio_sha256": "{sha256(self.audio(surah))}",\n  "phrases": [\n{lines}\n  ]\n}}\n'
        file.write_text(text, encoding="utf-8", newline="\n")

    def read_stops(self, surah: int) -> list[Phrase]:
        """Return the phrases, but only if the recording is still the one that they were found in."""
        stops = json.loads(self.stops_file(surah).read_text(encoding="utf-8"))
        if stops["audio_sha256"] != sha256(self.audio(surah)):
            raise SystemExit(f"The recording of surah {surah} has changed. Find its stops again.")
        phrases = [Phrase(*phrase["verses"], phrase["start_ms"], phrase["end_ms"]) for phrase in stops["phrases"]]
        for phrase in phrases:
            if phrase.start_ms >= phrase.end_ms:
                raise SystemExit(f"Surah {surah} has a phrase that ends before it starts: {phrase}")
        for phrase, following in zip(phrases, phrases[1:]):
            if phrase.end_ms > following.start_ms or phrase.last_verse > following.first_verse:
                raise SystemExit(f"Surah {surah} has phrases in the wrong order: {phrase}, {following}")
        return phrases


def fetch(url: str, file: Path) -> Path:
    if not file.exists():
        file.parent.mkdir(parents=True, exist_ok=True)
        partial = file.with_suffix(".part")
        request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
        with urllib.request.urlopen(request, timeout=60) as response, partial.open("wb") as target:
            shutil.copyfileobj(response, target)
        partial.replace(file)
    return file


def sha256(file: Path) -> str:
    with file.open("rb") as source:
        return hashlib.file_digest(source, "sha256").hexdigest()


def decode(audio: Path, samples_per_ms: int = SAMPLES_PER_MS) -> np.ndarray:
    command = [FFMPEG, "-v", "error", "-i", audio, "-ac", "1", "-ar", str(samples_per_ms * 1000)]
    command += ["-f", "s16le", "-"]
    return np.frombuffer(subprocess.run(command, capture_output=True, check=True).stdout, dtype=np.int16)


def describe(phrases: list[Phrase]) -> str:
    """Return the text of phrases.txt, which tells the app what is in the sound files."""
    phrases_in_verse = Counter(phrase.first_verse for phrase in phrases)
    so_far = Counter()
    lines = []
    for phrase in phrases:
        verse = phrase.first_verse
        so_far[verse] += 1
        recited_ms = phrase.end_ms - phrase.start_ms
        lines.append(f"{verse} {phrase.last_verse} {so_far[verse]} {phrases_in_verse[verse]} {recited_ms}\n")
    return "".join(lines)
