# Pump Reminder 💧

A small Android app so we never miss the 6 AM water supply again.

Made to be easy for parents: big text, big buttons, two simple tabs (Home / Settings), English or বাংলা.

## What it does
- **Three daily alarms** (default 5:30 AM, 4:00 PM, 10:30 PM) - tap a time to change it, switch any off.
- The alarm fills the screen, rings, and **speaks out loud** ("Water is coming. Please turn on the pump.") until someone taps a button.
- **Pump timer** - choose the run time (default 25 min, use − / + or tap the number). Tapping **Pump started** on the alarm, or **Start pump** in the app, starts the countdown.
- When the time is up, a second alarm rings: **Turn OFF the pump** (or run 5 more minutes).
- Alarms survive phone restarts.

## Install
1. On your Android phone, open the **Releases** page of this repo → latest → download `PumpReminder.apk`.
2. Open it. If asked, allow "Install unknown apps" for your browser/Files app.
3. Open the app, allow notifications, and tap any yellow warning boxes it shows
   (full-screen alarms, battery "Unrestricted"). Then press **Test alarm now**.

New builds install over the old one and keep your settings.

## Build
Every push to `main` builds the APK with GitHub Actions and replaces the `latest` release.
