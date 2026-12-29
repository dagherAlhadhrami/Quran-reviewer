# Quran Reviewer · مراجعة القرآن

An offline Android app for memorizing the Quran and keeping it memorized. It schedules each page for review based on how well you recalled it. The interface is in Arabic.

تطبيق أندرويد يعمل دون إنترنت لحفظ القرآن الكريم ومراجعته. يحدد موعد مراجعة كل صفحة بحسب قوة حفظك لها.

## Features

- **Add by mushaf page:** choose from all 604 pages of the Madinah mushaf, grouped by juz and searchable by page number or surah name. You can also enter an ayah range.
- **Memorization plan:** queue the pages you want to memorize, study them in any order, and move each one to review when it's done.
- **Scheduled review:** rate each page ضعيف, متوسط or قوي, and the app decides when it comes back.
- **Review by surah:** go through the due pages of one surah together.
- **Tafsir:** tap an ayah to read المختصر, الجلالين and السعدي, where available.
- **Backup and restore:** save your progress to a JSON file wherever you choose.

## How reviews are scheduled

| Rating | First review | Second review | After that |
|---|---|---|---|
| ضعيف (weak) | 1 day | 1 day | 1 day |
| متوسط (medium) | 1 day | 3 days | about 1.3× the last interval |
| قوي (strong) | 3 days | 7 days | up to 2× the last interval |

- A page rated قوي every time comes back after 3, 7, 14, 28, 56, 112 and 224 days. There is no maximum.
- Each ضعيف rating makes later intervals grow more slowly, and each قوي rating speeds them up again.
- A page rated before it is due only gets credit for the days that have passed.

The rules are in [`ReviewScheduler.kt`](app/src/main/java/com/example/quranreviewer/data/ReviewScheduler.kt).

## Privacy

The app does not request internet access and has no accounts, ads or analytics. Your progress is stored on your device. Android's own backup may copy it to your Google account if you have that turned on.

## Build

You need a recent Android Studio with Android SDK 36. The app runs on Android 11 (API 30) and later.

```sh
git clone https://github.com/dagherAlhadhrami/Quran-reviewer.git
cd Quran-reviewer
./gradlew assembleDebug
```

Run the unit tests with:

```sh
./gradlew testDebugUnitTest
```

The tests also check the bundled data: all 114 surahs are present, and the 604 pages cover all 6,236 ayahs exactly once.

The app is written in Kotlin with Jetpack Compose. Gson is the only library outside AndroidX.

## Data sources

- **Page boundaries:** King Fahd Glorious Quran Printing Complex (KFGQPC) Hafs data, as included in [quran-meta](https://github.com/quran-center/quran-meta). They follow the newer Madinah print. The older 1405 AH print starts 25 of the 604 pages at a different ayah.
- **Quran text:** checked against the KFGQPC data for missing, merged or altered ayahs. The check compares letters, not diacritics.
- **Tafsir:** المختصر في التفسير (Tafsir Center for Quranic Studies), تفسير الجلالين and تفسير السعدي. The entries for 11 surahs come from [Quran-Data-JSON](https://github.com/meibassam/Quran-Data-JSON).

The Quran text and tafsir belong to their respective publishers. If you find a mistake in either, please open an issue with the surah and ayah number.

## License

The code is released under the [MIT License](LICENSE). The license does not cover the Quran text or the tafsir in `app/src/main/assets` and `app/src/androidTest/assets`, which belong to their respective publishers.
