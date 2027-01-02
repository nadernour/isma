# The task

Match the meaning of some verses of the Quran in another language to the parts in which reciters recite them. An app shows the Arabic words that are being recited, with only the meaning of those words below. Care matters more than speed: this is the Quran, and a wrong match shows a wrong meaning.

Read `worksheet.txt` in this folder completely. It can have more than 2,000 lines, so read it in parts. For each verse it has the whole translation (TEXT:), then the Arabic, cut at every place where some reciter stops or starts. Each place is a line such as `2|7|6|  <the Arabic from there to the next place>`: the surah, the verse, and the number of the Arabic word after the place.

Write `answers.txt` in this folder (UTF-8, no comments or empty lines), with exactly one line for each place, in the order of the worksheet:

- `2|7|6|and over their`: the first words of the translation that belong to the Arabic from this place on. Copy them exactly from TEXT:, with brackets, quotes, accents and capitals. Start at a word after a space, and take enough words (usually 2 to 4) that they occur only once in the verse.
- `2|7|6|-|reason`: the translation can't be split there, with the reason. Use one of these if it fits: `other word order`, `no words of its own` or `its "not" is in the part before`. Explain more in your report, not here.

# The rules

- Split only where the translation before the place gives the meaning of the Arabic before it, and the translation after it gives the meaning of the Arabic after it. Check both sides, back to the place before and on to the place after. If something from one side is on the other side in the translation, don't split.
- Words in [brackets] or (brackets), which the translators added, go with the part that they explain. An opening quote or a [saying] goes with the words that it introduces. A dash at a place stays at the end of the part before.
- A "not" stays with what it is about. In "Do not spy or backbite each other", the part "or backbite each other" alone would say the opposite, so don't split there. This is common where the Arabic part starts with وَلَا. It is the same for a list after one "not", like the relatives in 33:55, where the translation doesn't repeat it.
- Another word order inside a part is fine, as long as nothing crosses the place.
- The splits of a verse are in the same order in both languages.
- In doubt, don't split, and write why.

# How to work

Do the matching yourself, by understanding both languages. Don't write a script that guesses matches. You can write the answers in batches. Work only in this folder, also for your own helper files: don't open other files of this computer, don't use the web, and don't start other agents. Someone else does the same work, and the two are only useful if neither sees the other.

At the end, run this in the folder, and correct everything until it finds no problems:

    python "SCRIPT" check .

Then put every Arabic part beside its translation, and read all of them once more for the meaning.

Report how many places are split and how many are not, and list the doubtful ones with a reason. Say so too if the text of a verse looks wrong or incomplete.
