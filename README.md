# Travlet

Point your phone at a price tag, menu or receipt and Travlet reads the price, converts it to your home currency, shows how much of today's travel budget it uses, and saves it to your trip.

COMP3330 Interactive Mobile Application Design and Programming · Group 14 · Terence Yang (3036717520)

## Features

- Scan prices with the camera, or upload a receipt photo from the camera roll
- Reads English, Chinese (Simplified and Traditional), Japanese, Korean and Hindi text on the phone (Google ML Kit)
- Picks the total out of a full receipt and ignores change, card numbers and service charges
- Converts to your home currency with daily exchange rates (Frankfurter API), cached for offline use
- Trip budgets split evenly or set per day; today's allowance adapts to what you have spent
- Add expenses by hand, log them on earlier days, edit or delete them
- Spending charts by category and by day, colour-coded budget bars and budget alerts at 80% and 100%
- Optional English translation of item names, shown as a suggestion

## Requirements

- Android Studio (recent stable version)
- An Android phone or emulator running Android 8.0 (API 26) or newer
- A camera for scanning, and internet for exchange rates

## Build and run

1. Open this folder in Android Studio and wait for Gradle to sync.
2. Connect a phone with USB debugging turned on, or start an emulator.
3. Press **Run**. Allow camera access when asked.

To install without Android Studio, build an APK with **Build → Build APK(s)** and open the APK on the phone.

## Tests

Unit tests for the price parser, receipt rules and budget maths are in `app/src/test`. Right-click that folder in Android Studio and choose **Run Tests**, or run:

```
./gradlew test
```

## Project structure

```
app/src/main/java/com/terence/travlet/
├── MainActivity.kt      navigation between screens
├── AppState.kt          open trip, expenses and settings
├── data/                models, SQLite database, budget maths, price parsing, receipt rules, exchange rates
├── scan/                ML Kit text recognition, row grouping, translation
├── notify/              budget alerts
└── ui/                  Jetpack Compose screens and shared components
```

## Built with

- Kotlin, Jetpack Compose and Material 3
- CameraX and the Android photo picker
- Google ML Kit: Text Recognition v2, Translation and Language ID
- Frankfurter exchange-rate API (European Central Bank data)
- SQLite and SharedPreferences
- Font: Hanken Grotesk (SIL Open Font License)
