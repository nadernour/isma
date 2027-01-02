# Matching a translation

`../assets/quran/LANGUAGE-parts.txt` says where the translation of a verse can be split. `english-parts.txt` explains its lines and the rules. A new translation has about 6,800 places to match, and a new reciter only adds a few to each. Run everything from this folder; `LANGUAGE` is a name like `indonesian`:

1. `python3 translation_parts.py sheets LANGUAGE` writes worksheets with the places that are missing into `build/matching/LANGUAGE`. Every one is there twice, like `1a` and `1b`.
2. Two people or AI agents match each worksheet, without seeing each other's answers. All they need is in the folder, and `task.md` explains it. For an agent, this is enough: "Your folder is FOLDER. Read task.md there and do what it says, working only in that folder." A worksheet takes an agent a few minutes.
3. Read their reports. They name the doubtful places, and sometimes a mistake in the text.
4. `python3 translation_parts.py compare LANGUAGE` shows where the two differ. Decide by the rules, and correct the wrong answer in its folder, until nothing differs. Two agents can make the same mistake, so this doesn't replace step 7.
5. `python3 translation_parts.py merge LANGUAGE` puts the answers into the list.
6. `python3 translation_parts.py negations LANGUAGE` shows parts that may have lost their "not", like "or backbite each other". Where that is true, write `-` and the reason in the list instead of the first words. Some will be fine. Write the words for "not" of a new language in the script first.
7. Take the surahs out of `notDoneYet` in `TranslationPartsTest`, and run [the app's tests](../../android/README.md#devpy). Then listen to some surahs in the app, with someone who knows the language.
