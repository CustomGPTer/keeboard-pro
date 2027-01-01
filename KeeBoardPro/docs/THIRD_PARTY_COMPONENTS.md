# Required bundled component notices

KeeBoard application source, UI, gesture handling, lexical ranking, clipboard controls and artwork generation are original work, copyright Jonathan Jackson. No HeliBoard, FlorisBoard, AnySoftKeyboard, FUTO or Gboard application code is included.

These separate components retain their own required notices, shown in About → Licences:

- English SCOWL/Hunspell-derived dictionaries from wooorm/dictionaries: original dictionary MIT/BSD notices and their component notices are included in full.
- Noto Color Emoji font: SIL Open Font License 1.1.
- Unicode emoji-test data and CLDR English annotations: Unicode licence. The emoji suggestion list (assets/emoji_words.txt, built by scripts/build_emoji_words.py) is hand-picked, with the rest taken from the Unicode emoji names.
- Vosk Android 0.3.75 speech engine and small English US 0.15 model: Apache 2.0. The model is an English recognition model, not a translation database.
- JNA 5.18.1: Apache 2.0 option selected; native libffi notices retained.
- Kaldi and OpenBLAS native component notices retained for Vosk dependencies.

APK and source component URLs/hashes are recorded in ASSET_SOURCES.json and EMOJI_KEYWORD_SOURCES.json. The optional refresh script corrects Noto's current 2D font path. The APK is built from bundled bytes without contacting these sources.

Original built-in media consists of 24 animated greeting GIFs, 24 greeting stickers and 12 combination stickers. It is not Google's Emoji Kitchen catalogue or an online GIF service.

Word data added in KeeBoard 1.0.3 / KeeBoard Pro 1.0.5 (both shown in About → Licences):

- Word frequencies (assets/en_freq.txt): derived from wordfreq 3.1.1 data by Robyn Speer, CC BY-SA 4.0; the derived table is shared under the same licence.
- Word pairs (assets/en_next.txt): derived from the SymSpell / symspellpy 6.9.0 English unigram and bigram dictionaries (MIT), which were built from Google Books Ngram data (CC BY 3.0).
- scripts/build_word_model.py rebuilds both files from deps/wordfreq and deps/symspell. The ranking, typo handling and next-word code in LanguageEngine.java is original.
