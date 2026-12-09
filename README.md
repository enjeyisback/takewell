<p align="center"><img src="design/brand/symbol.png" width="160" alt="Takewell logo"></p>

# Takewell

A medicine reminder for Android that rings until you answer. No account, no ads, and everything stays on your phone.

## What it does

- **Alarms that don't give up.** Each dose rings full-screen, even over the lock screen, and rings again until you
  take, snooze or skip it. Several medicines due at once ring as one alarm.
- **Any schedule.** Once to several times a day, specific weekdays, every few hours or days, on/off cycles,
  as needed, step-down (taper) doses and a set course length.
- **Today at a glance.** A week strip, one card per reminder time, tap a dose for Taken or Skipped, log an extra
  dose, and a gentle catch-up for doses you didn't answer.
- **Stock and refills.** Counts down with every dose and reminds you before you run out.
- **Progress.** Monthly calendar, streaks, and a PDF or CSV report to share with your doctor.
- **Health log.** Water (with optional reminders), mood, sleep, blood pressure, glucose, HbA1c, weight,
  temperature and SpO2.
- **Family and pets.** Separate profiles, each with their own medicines and history.
- **Widgets, backup and restore, light and dark themes.**

## Privacy

All data lives on the phone in a local database. The only network request is an optional check (when the app opens and once a day) of this
repository's [releases](../../releases) for a newer version (Settings → App updates); it sends nothing about you or
your medicines. Updates are installed only if they are signed with the same key as the installed app.

## Install

1. Download the latest `takewell-*.apk` from [Releases](../../releases) and open it on your phone
   (allow installs from your browser or file manager when asked).
2. On first launch, allow notifications and exact alarms.
3. **Xiaomi / Redmi / POCO:** also allow *Show on lock screen*, *Display pop-up windows while running in the
   background* and *Autostart* (the app links to these screens), or alarms may be silent or late.

Android 8.0 or newer.

## Build

Requirements: JDK 17 and the Android SDK (`local.properties` with `sdk.dir`).

```bash
./gradlew :app:assembleDebug          # debug APK
./gradlew :app:testDebugUnitTest      # unit tests (schedule engine, adherence, updater)
```

Signed release: copy `keystore.properties.example` to `keystore.properties`, point it at your keystore, then
`./gradlew :app:assembleRelease`.

Design tokens live in `design/tokens.json`; regenerate the Kotlin with `python design/gen_tokens.py` and check
contrast with `python design/contrast.py design/tokens.json`. Icons and splash pieces are rebuilt from
`design/brand/` with `python tools/make_brand_assets.py`.

Kotlin, Jetpack Compose, Room, WorkManager, Glance. No analytics, no ad SDKs.

## Licence

[MIT](LICENSE)
